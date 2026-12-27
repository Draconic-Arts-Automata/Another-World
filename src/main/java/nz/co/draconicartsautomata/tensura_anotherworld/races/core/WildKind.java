package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.List;

/**
 * The races met in the wild: the stages each one's named self goes through ({@code tensura_anotherworld:<stage>}, body
 * and race alike), and what a wild one is.
 *
 * @param lines    each line's stages, first the wild one (insectars have a line for every kind)
 * @param health   its health (its race adds to it or takes from it: a pixie's takes 6), bite, armour, and magicules (its aura is a quarter as much)
 */
public record WildKind(List<List<String>> lines, double health, double bite, double armor, double speed, double magicule, boolean flies) {
    public static final WildKind KOBOLD = new WildKind(List.of(List.of("kobold", "high_kobold")), 18, 3, 1, 0.3, 700, false);
    public static final WildKind PIXIE = new WildKind(List.of(List.of("pixie", "fairy_noble", "fairy_queen")), 16, 2, 0, 0.3, 4000, true);
    public static final WildKind DRYAD = new WildKind(List.of(List.of("dryad", "elder_dryad", "dryad_sovereign")), 30, 4, 2, 0.26, 6000, false);
    public static final WildKind INSECTAR = new WildKind(List.of(List.of("beetle_insectar", "greater_beetle_insectar"),
            List.of("mantis_insectar", "greater_mantis_insectar"), List.of("wasp_insectar", "greater_wasp_insectar"),
            List.of("ant_insectar", "greater_ant_insectar")), 30, 6, 6, 0.31, 3000, false);

    /** Which stage of its line a body is (0: as it is found in the wild). */
    public int stage(String body) {
        for (List<String> line : lines) if (line.contains(body)) return line.indexOf(body);
        return 0;
    }

    /** The body at another stage of the same line. */
    public String at(String body, int stage) {
        for (List<String> line : lines) if (line.contains(body)) return line.get(Math.max(0, Math.min(line.size() - 1, stage)));
        return lines.get(0).get(0);
    }

    public int lastStage() {
        return lines.get(0).size() - 1;
    }

    /** Every body one of this kind may wear. */
    public List<String> bodies() {
        return lines.stream().flatMap(List::stream).toList();
    }
}
