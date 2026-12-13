package ro.nibiru.events.openstage;

/** A paid place in the queue: what the player plays and what they gave for it. */
record Ticket(String order, int price, ShowSpec.Instrument instrument, ShowSpec.Song song) {
}
