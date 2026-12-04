package vfx;

import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;

import engine.GameColors;
import entity.ShipSkin;
import entity.ShipType;

/**
 * Custom sprites for the selectable player ships and the bullets. They keep
 * the original 13x8 ship and 3x5 bullet sizes so hitboxes are unchanged.
 */
public final class ShipSprites {

    /** Classic fighter with side cannons for the Standard Ship. */
    private static final boolean[][] STANDARD = parse(
            "......#......",
            "......#......",
            ".....###.....",
            "..#..###..#..",
            ".###########.",
            "#############",
            "###.#####.###",
            "##.........##");

    /** Delta-wing jet with twin exhausts for the Speedster. */
    private static final boolean[][] SPEEDSTER = parse(
            "......#......",
            ".....###.....",
            ".....#.#.....",
            "....#####....",
            "..#########..",
            ".###########.",
            "##..##.##..##",
            "#....#.#....#");

    /** Twin-cannon turret on armored treads for the Heavy Tank. */
    private static final boolean[][] TANK = parse(
            "....#...#....",
            "....#...#....",
            "...#######...",
            "..#########..",
            "#############",
            "#.#.#.#.#.#.#",
            "#############",
            ".###########.");

    private static final Color[] SOLAR_FLARE_PALETTE = {
            new Color(165, 32, 32),
            new Color(235, 68, 44),
            new Color(255, 148, 38),
            new Color(255, 224, 72),
            new Color(255, 250, 220)
    };

    private static final Color[] CYBER_NEON_PALETTE = {
            new Color(32, 38, 74),
            new Color(116, 46, 178),
            new Color(242, 62, 196),
            new Color(46, 236, 255),
            new Color(230, 252, 255)
    };

    private static final Color[] ROYAL_VANGUARD_PALETTE = {
            new Color(28, 46, 98),
            new Color(54, 102, 214),
            new Color(126, 178, 255),
            new Color(246, 198, 66),
            new Color(248, 246, 232)
    };

    private static final Color[] DREADNOUGHT_PALETTE = {
            StageEightBossSprite.SHADE,
            StageEightBossSprite.HULL,
            StageEightBossSprite.ARMOR,
            StageEightBossSprite.CORE,
            StageEightBossSprite.GLOW
    };

    private static final Map<ShipSkin, Map<ShipType, Color[][]>> SKIN_SPRITES = buildSkinSprites();

    /** Plasma bolt: white-hot core, blue glow and a spark trail. */
    private static final Color[][] PLAYER_BULLET = parseColors("WB",
            new Color[] { Color.WHITE, GameColors.PLAYER_BULLET },
            ".W.",
            "BWB",
            "BWB",
            ".B.",
            "B.B");

    /** Falling fireball: bright red body, white-hot core, orange sparks. */
    private static final Color[][] ENEMY_BULLET = parseColors("RWO",
            new Color[] { GameColors.ENEMY_BULLET_GLOW, Color.WHITE,
                    GameColors.ENEMY_BULLET },
            "O.O",
            "RRR",
            "RWR",
            "RWR",
            ".R.");

    private ShipSprites() {
    }

    private static Map<ShipSkin, Map<ShipType, Color[][]>> buildSkinSprites() {
        Map<ShipSkin, Map<ShipType, Color[][]>> skins = new EnumMap<>(ShipSkin.class);

        Map<ShipType, Color[][]> solar = new EnumMap<>(ShipType.class);
        solar.put(ShipType.STANDARD, parseColors("DROYW", SOLAR_FLARE_PALETTE,
                "......Y......",
                "......O......",
                ".....OYO.....",
                "..Y..OWO..Y..",
                ".ORRRWWWRRRO.",
                "DRRRRRRRRRRRD",
                "DRD.OYYYO.DRD",
                "OO.........OO"));
        solar.put(ShipType.SPEEDSTER, parseColors("DROYW", SOLAR_FLARE_PALETTE,
                "......W......",
                ".....OYO.....",
                ".....R.R.....",
                "....ORWRO....",
                "..OORWWWROO..",
                ".ORDRRRRRDRO.",
                "YO..DR.RD..OY",
                "Y....O.O....Y"));
        solar.put(ShipType.TANK, parseColors("DROYW", SOLAR_FLARE_PALETTE,
                "....Y...Y....",
                "....O...O....",
                "...ORRRRRO...",
                "..DRROWORRD..",
                "DDRRROOORRRDD",
                "O.Y.O.W.O.Y.O",
                "DDRRRRRRRRRDD",
                ".DDDOOOOODDD."));
        skins.put(ShipSkin.SOLAR_FLARE, solar);

        Map<ShipType, Color[][]> cyber = new EnumMap<>(ShipType.class);
        cyber.put(ShipType.STANDARD, parseColors("NPMCW", CYBER_NEON_PALETTE,
                "......C......",
                "......C......",
                ".....CWC.....",
                "..M..PWP..M..",
                ".MPNNCWCNNPM.",
                "CNNPPMMMPPNNC",
                "MNN.CMMMC.NNM",
                "CC.........CC"));
        cyber.put(ShipType.SPEEDSTER, parseColors("NPMCW", CYBER_NEON_PALETTE,
                "......C......",
                ".....CWC.....",
                ".....M.M.....",
                "....MPWPM....",
                "..CPNWWWNPC..",
                ".CMPNNNNNPMC.",
                "CM..PN.NP..MC",
                "C....M.M....C"));
        cyber.put(ShipType.TANK, parseColors("NPMCW", CYBER_NEON_PALETTE,
                "....C...C....",
                "....M...M....",
                "...CPPPPPC...",
                "..NNPMWMPNN..",
                "CNNNPPPPPNNNC",
                "M.C.M.W.M.C.M",
                "CNNNMMMMMNNNC",
                ".NNCCCCCCCNN."));
        skins.put(ShipSkin.CYBER_NEON, cyber);

        Map<ShipType, Color[][]> royal = new EnumMap<>(ShipType.class);
        royal.put(ShipType.STANDARD, parseColors("SBLGI", ROYAL_VANGUARD_PALETTE,
                "......G......",
                "......I......",
                ".....GLG.....",
                "..G..BLB..G..",
                ".GBBSIIISBBG.",
                "SBBGGGGGGGBBS",
                "SBS.GLLLG.SBS",
                "GG.........GG"));
        royal.put(ShipType.SPEEDSTER, parseColors("SBLGI", ROYAL_VANGUARD_PALETTE,
                "......I......",
                ".....GLG.....",
                ".....B.B.....",
                "....GBIBG....",
                "..GBSIIISBG..",
                ".GGBBBBBBBGG.",
                "GL..SB.BS..LG",
                "G....L.L....G"));
        royal.put(ShipType.TANK, parseColors("SBLGI", ROYAL_VANGUARD_PALETTE,
                "....G...G....",
                "....I...I....",
                "...GBBBBBG...",
                "..SSBGLGBSS..",
                "SBBBGGGGGBBBS",
                "G.L.G.I.G.L.G",
                "SBBBBBBBBBBBS",
                ".SSSGGGGGSSS."));
        skins.put(ShipSkin.ROYAL_VANGUARD, royal);

        Map<ShipType, Color[][]> dreadnought = new EnumMap<>(ShipType.class);
        dreadnought.put(ShipType.STANDARD, parseColors("SHACG", DREADNOUGHT_PALETTE,
                "......G......",
                "......C......",
                ".....ACA.....",
                "..A..HCH..A..",
                ".AHHAGCGAHHA.",
                "SHHACCCCCAHHS",
                "CHS.HAAAH.SHC",
                "SS.........SS"));
        dreadnought.put(ShipType.SPEEDSTER, parseColors("SHACG", DREADNOUGHT_PALETTE,
                "......G......",
                ".....ACA.....",
                ".....H.H.....",
                "....HCGCH....",
                "..AAHCCCHAA..",
                ".AHHASSSAHHA.",
                "AC..SH.HS..CA",
                "C....A.A....C"));
        dreadnought.put(ShipType.TANK, parseColors("SHACG", DREADNOUGHT_PALETTE,
                "....G...G....",
                "....C...C....",
                "...AHCHCHA...",
                "..SHACGCAHS..",
                "SHHACCCCCAHHS",
                "C.G.H.C.H.G.C",
                "SHHAAAAAAAHHS",
                ".SSSHHHHHSSS."));
        skins.put(ShipSkin.DREADNOUGHT, dreadnought);

        return skins;
    }

    /**
     * Returns the sprite for a ship type.
     *
     * @param shipType
     *            Ship type to look up.
     * @return Sprite indexed [x][y].
     */
    public static boolean[][] forType(final ShipType shipType) {
        switch (shipType) {
        case SPEEDSTER:
            return SPEEDSTER;
        case TANK:
            return TANK;
        default:
            return STANDARD;
        }
    }

    /**
     * Returns hull-specific multi-color pixel art for a themed skin, or null
     * when the ship should render in its default monochrome appearance.
     *
     * @param shipType
     *            Ship hull type.
     * @param skin
     *            Equipped skin theme.
     * @return Pixel colors indexed [x][y] (null where transparent), or null for default.
     */
    public static Color[][] forShip(final ShipType shipType, final ShipSkin skin) {
        if (shipType == null || skin == null || skin == ShipSkin.DEFAULT) {
            return null;
        }
        Map<ShipType, Color[][]> byHull = SKIN_SPRITES.get(skin);
        return byHull == null ? null : byHull.get(shipType);
    }

    /**
     * @return Player bullet pixel colors indexed [x][y]; null where empty.
     */
    public static Color[][] playerBullet() {
        return PLAYER_BULLET;
    }

    /**
     * @return Enemy bullet pixel colors indexed [x][y]; null where empty.
     */
    public static Color[][] enemyBullet() {
        return ENEMY_BULLET;
    }

    private static boolean[][] parse(final String... rows) {
        boolean[][] sprite = new boolean[rows[0].length()][rows.length];
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++)
                sprite[x][y] = rows[y].charAt(x) == '#';
        return sprite;
    }

    private static Color[][] parseColors(final String legend,
            final Color[] colors, final String... rows) {
        Color[][] sprite = new Color[rows[0].length()][rows.length];
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++) {
                int key = legend.indexOf(rows[y].charAt(x));
                if (key >= 0)
                    sprite[x][y] = colors[key];
            }
        return sprite;
    }
}
