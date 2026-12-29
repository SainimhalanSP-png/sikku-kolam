package sikku.kolam;

import java.util.List;
import java.util.stream.Collectors;

/** One closed line of a kolam, as the dots it bends around, in the order a hand would reach them. */
public record Line(List<Step> steps) {

    /**
     * The line comes in through one side of a dot, bends round it and leaves through another. turned counts
     * how many sides it goes past before it leaves; when it goes all the way round and back out through the
     * side it came in by, that is all of them. A dot with a ring of its own has in and out set to -1.
     */
    public record Step(int dot, int in, int out, boolean clockwise, int turned) {
        public boolean ring() { return in < 0; }

        /** The side where this stretch of line begins if you go round the dot clockwise, whichever way it was drawn. */
        int stretch() { return ring() ? 0 : clockwise ? in : out; }
    }

    /**
     * The line as a list of hand movements, in the notation of Waring (2012) for straight rows. o1 is a quarter of
     * the way round a dot, o4 all the way round, c1 a ring of its own. d1 to d4 are the same between two crossings
     * in the middle of four dots. t1 to t4 go from one kind of crossing to the other, an eighth further round.
     */
    String gestures() {
        return steps.stream()
                .map(s -> s.ring() ? "c1" : "otd".charAt(s.in() % 2 + s.out() % 2) + "" + s.turned() / 2)
                .collect(Collectors.joining(" "));
    }
}
