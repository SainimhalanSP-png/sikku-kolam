package sikku.kolam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** The turns and mirrors that leave a kolam looking exactly the same. */
public record Symmetry(List<Move> kept) {

    public static Symmetry of(Kolam kolam) {
        return new Symmetry(kolam.layout().moves().stream()
                .filter(move -> kolam.moved(move).equals(kolam))
                .toList());
    }

    /** How many times it matches itself in one full turn: 4 for a quarter turn, 1 for no turn at all. */
    public int turns() {
        return (int) kept.stream().filter(m -> !m.mirror()).count();
    }

    /** Directions of the mirror lines in degrees. 0 is level, 90 is upright. */
    public List<Integer> mirrors() {
        return kept.stream().filter(Move::mirror).map(Move::degrees).toList();
    }

    /**
     * Every symmetry contained in this one, the fullest first. A kolam with a quarter turn and four mirrors
     * can give up the mirrors and keep the turn, or give up everything except one mirror, and so on.
     */
    public List<Symmetry> parts() {
        List<Symmetry> parts = new ArrayList<>();
        for (Move a : kept) {
            for (Move b : kept) {
                Symmetry part = new Symmetry(closed(a, b));
                if (!parts.contains(part)) parts.add(part);
            }
        }
        parts.sort(Comparator.comparingInt((Symmetry s) -> s.kept.size()).thenComparingInt(Symmetry::turns).reversed());
        return parts;
    }

    /** Everything that can be reached by repeating two moves in any order. */
    private List<Move> closed(Move a, Move b) {
        List<Move> group = new ArrayList<>(List.of(kept.getFirst()));
        for (int i = 0; i < group.size(); i++) {
            for (Move next : List.of(a, b)) {
                int[] landed = group.get(i).then(next);
                Move both = kept.stream().filter(m -> Arrays.equals(m.dotTo(), landed)).findFirst().orElseThrow();
                if (!group.contains(both)) group.add(both);
            }
        }
        return kept.stream().filter(group::contains).toList();
    }

    public String describe() {
        String turn = switch (turns()) {
            case 2 -> "a half turn";
            case 3 -> "a third of a turn";
            case 4 -> "a quarter turn";
            case 6 -> "a sixth of a turn";
            default -> "";
        };
        int count = mirrors().size();
        String mirror = switch (count) {
            case 0 -> "";
            case 1 -> "one mirror line, " + switch (mirrors().getFirst()) {
                case 0 -> "side to side";
                case 90 -> "top to bottom";
                default -> "on a slant";
            };
            default -> count + " mirror lines";
        };
        if (turn.isEmpty() && mirror.isEmpty()) return "none";
        if (turn.isEmpty() || mirror.isEmpty()) return turn + mirror;
        return turn + " and " + mirror;
    }
}
