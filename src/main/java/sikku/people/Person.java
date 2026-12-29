package sikku.people;

/** Someone with an account. A keeper can also check and publish what others add. */
public record Person(long id, String name, boolean keeper) {}
