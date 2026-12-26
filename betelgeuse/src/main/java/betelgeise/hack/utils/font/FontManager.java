package betelgeise.hack.utils.font;

import betelgeise.hack.b;
import betelgeise.hack.utils.font.api.Font;
import betelgeise.hack.utils.font.api.msdf.MsdfFont;

public class FontManager {
    public Font[] CONSOLAS;
    public Font[] CIRCULAR;
    public Font[] BENZIN;
    public Font[] TAHOMA;
    public Font[] U2000;
    public Font[] SFPRO;
    public Font[] SFPD;
    public Font[] SFUI;
    public Font[] SF;
    public Font[] COMFORTAA_BOLD;
    public Font[] ICONS;

    public Font[][] FONTS;

    public FontManager() {
        String[] paths = {
                b.NAME.toLowerCase() + "/fonts/sf",
                b.NAME.toLowerCase() + "/fonts/sfui",
                b.NAME.toLowerCase() + "/fonts/sfpd",
                b.NAME.toLowerCase() + "/fonts/sfpro",
                b.NAME.toLowerCase() + "/fonts/u2000",
                b.NAME.toLowerCase() + "/fonts/tahoma",
                b.NAME.toLowerCase() + "/fonts/benzin",
                b.NAME.toLowerCase() + "/fonts/circular",
                b.NAME.toLowerCase() + "/fonts/consolas",
                b.NAME.toLowerCase() + "/fonts/comfortaa",
                b.NAME.toLowerCase() + "/fonts/icons-nur"
        };

        Font[] fonts = {
                new Font(MsdfFont.builder().fromPath(paths[0]).build()),
                new Font(MsdfFont.builder().fromPath(paths[1]).build()),
                new Font(MsdfFont.builder().fromPath(paths[2]).build()),
                new Font(MsdfFont.builder().fromPath(paths[3]).build()),
                new Font(MsdfFont.builder().fromPath(paths[4]).build()),
                new Font(MsdfFont.builder().fromPath(paths[5]).build()),
                new Font(MsdfFont.builder().fromPath(paths[6]).build()),
                new Font(MsdfFont.builder().fromPath(paths[7]).build()),
                new Font(MsdfFont.builder().fromPath(paths[8]).build()),
                new Font(MsdfFont.builder().fromPath(paths[9]).build()),
                new Font(MsdfFont.builder().fromPath(paths[10]).build()) // Инициализация иконок через MSDF
        };

        SF = new Font[]{ fonts[0].withSize(14.f), fonts[0].withSize(16.f), fonts[0].withSize(18.f) };
        SFUI = new Font[]{ fonts[1].withSize(14.f), fonts[1].withSize(16.f), fonts[1].withSize(18.f) };
        SFPD = new Font[]{ fonts[2].withSize(14.f), fonts[2].withSize(16.f), fonts[2].withSize(18.f), fonts[2].withSize(24.f) };
        SFPRO = new Font[]{ fonts[3].withSize(14.f), fonts[3].withSize(16.f), fonts[3].withSize(18.f) };
        U2000 = new Font[]{ fonts[4].withSize(14.f), fonts[4].withSize(16.f), fonts[4].withSize(18.f) };
        TAHOMA = new Font[]{ fonts[5].withSize(14.f), fonts[5].withSize(16.f), fonts[5].withSize(18.f) };
        BENZIN = new Font[]{ fonts[6].withSize(14.f), fonts[6].withSize(16.f), fonts[6].withSize(18.f), fonts[6].withSize(24.f) };
        CIRCULAR = new Font[]{ fonts[7].withSize(14.f), fonts[7].withSize(16.f), fonts[7].withSize(18.f) };
        CONSOLAS = new Font[]{ fonts[8].withSize(14.f), fonts[8].withSize(16.f), fonts[8].withSize(18.f) };
        COMFORTAA_BOLD = new Font[]{ fonts[9].withSize(14.f), fonts[9].withSize(16.f), fonts[9].withSize(18.f), fonts[9].withSize(24.f) };
        ICONS = new Font[]{
                fonts[10].withSize(14.f),
                fonts[10].withSize(16.f),
                fonts[10].withSize(18.f),
                fonts[10].withSize(24.f)
        };

        FONTS = new Font[][] {
                CONSOLAS, CIRCULAR, BENZIN, TAHOMA, SFPRO, SFPD, SFUI, SF, COMFORTAA_BOLD, ICONS
        };
    }
}