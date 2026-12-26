import sys
import struct
import numpy as np
import torch
import torch.nn as nn
import torch.optim as optim

F_IN = 19
F_OUT = 11
SEQ = 8
HID = 64
EPOCHS = 300
BATCH = 64
LR = 1e-3
TRAIN_MAGIC = 0xC1AD

def load_bin(path):
    with open(path, "rb") as f:
        magic = struct.unpack("i", f.read(4))[0]
        if magic != TRAIN_MAGIC:
            raise ValueError(f"Bad magic: {hex(magic)}. Expected {hex(TRAIN_MAGIC)}")
        
        count = struct.unpack("i", f.read(4))[0]
        n_feat = struct.unpack("i", f.read(4))[0]
        n_out = struct.unpack("i", f.read(4))[0]
        f2 = struct.unpack("d", f.read(8))[0]
        
        if n_feat != F_IN or n_out != F_OUT:
            raise ValueError(f"Shape mismatch: {n_feat}/{n_out} expected {F_IN}/{F_OUT}")

        n_total = n_feat + n_out
        raw = f.read(count * n_total * 4)
        data = np.frombuffer(raw, dtype=np.float32).reshape(count, n_total)
    return data[:, :n_feat].copy(), data[:, n_feat:].copy(), f2

def make_windows(X, Y, seq):
    N = len(X)
    W = N - seq + 1
    if W < 1:
        return np.zeros((0, seq, X.shape[1]), np.float32), np.zeros((0, seq, Y.shape[1]), np.float32)
    Xw = np.stack([X[i:i + seq] for i in range(W)])
    Yw = np.stack([Y[i:i + seq] for i in range(W)])
    return Xw, Yw

class RotGRU(nn.Module):
    def __init__(self):
        super().__init__()
        self.gru = nn.GRU(F_IN, HID, num_layers=2, batch_first=True)
        self.head = nn.Linear(HID, F_OUT)

    def forward(self, x):
        h, _ = self.gru(x)
        return self.head(h)

def loss_fn(pred, target):
    # pred & target shape: (B, SEQ, 11)
    # 0:2 - muY, muP
    # 2:4 - logvarY, logvarP
    # 4:11 - keys (logits)
    
    mu = pred[..., :2]
    logvar = torch.clamp(pred[..., 2:4], -6, 4)
    inv_var = torch.exp(-logvar)
    
    target_aim = target[..., :2]
    
    loss_aim = (0.5 * ((mu - target_aim) ** 2 * inv_var + logvar)).mean()
    
    logits = pred[..., 4:]
    target_keys = target[..., 4:]
    loss_keys = nn.functional.binary_cross_entropy_with_logits(logits, target_keys)
    
    return loss_aim + loss_keys

def main(path):
    X, Y, f2 = load_bin(path)
    print(f"Loaded {len(X)} states, f2: {f2}")
    
    if len(X) < SEQ + 10:
        print("Not enough data")
        return
        
    Xw, Yw = make_windows(X, Y, SEQ)
    print(f"Windows: {Xw.shape}")
    
    flat = Xw.reshape(-1, F_IN)
    mean = flat.mean(0).astype(np.float32)
    std = flat.std(0).astype(np.float32)
    std = np.where(std < 1e-6, 1.0, std).astype(np.float32)
    
    Xw = (Xw - mean) / std
    
    n = len(Xw)
    perm = np.random.permutation(n)
    split = int(n * 0.9)
    tr, va = perm[:split], perm[split:]
    
    Xtr = torch.tensor(Xw[tr])
    Ytr = torch.tensor(Yw[tr])
    Xva = torch.tensor(Xw[va])
    Yva = torch.tensor(Yw[va])
    
    model = RotGRU()
    opt = optim.AdamW(model.parameters(), lr=LR, weight_decay=1e-4)
    sched = optim.lr_scheduler.CosineAnnealingLR(opt, T_max=EPOCHS)
    
    for ep in range(EPOCHS):
        model.train()
        p2 = torch.randperm(len(Xtr))
        tot = 0.0
        for i in range(0, len(Xtr), BATCH):
            idx = p2[i:i + BATCH]
            xb = Xtr[idx]
            yb = Ytr[idx]
            pred = model(xb)
            loss = loss_fn(pred, yb)
            opt.zero_grad()
            loss.backward()
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            opt.step()
            tot += loss.item() * len(idx)
        sched.step()
        
        if ep % 20 == 0 or ep == EPOCHS - 1:
            model.eval()
            with torch.no_grad():
                pv = model(Xva)
                vl = loss_fn(pv, Yva).item()
            print(f"ep {ep} train {tot / len(Xtr):.4f} val {vl:.4f}")
            
    model.eval()
    dummy = torch.zeros(1, SEQ, F_IN)
    torch.onnx.export(model, dummy, "rotgru.onnx",
                      input_names=["x"], output_names=["y"],
                      dynamic_axes={"x": {0: "batch", 1: "seq"}})
                      
    with open("killaura_scaler.txt", "w") as f:
        f.write(",".join(f"{v:.8f}" for v in mean) + "\n")
        f.write(",".join(f"{v:.8f}" for v in std) + "\n")
        
    print("Saved rotgru.onnx + killaura_scaler.txt")

if __name__ == "__main__":
    p = sys.argv[1] if len(sys.argv) > 1 else "killaura_train.bin"
    main(p)