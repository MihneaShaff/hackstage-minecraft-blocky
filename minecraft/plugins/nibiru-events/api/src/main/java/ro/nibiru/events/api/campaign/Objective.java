package ro.nibiru.events.api.campaign;

/**
 * Un obiectiv dintr-o campanie.
 *
 * @param id          identificator in cadrul campaniei
 * @param type        tipul actiunii
 * @param target      la ce se refera actiunea (zona, eveniment, obiect...)
 * @param amount      de cate ori trebuie facuta
 * @param description text afisat jucatorului (MiniMessage)
 */
public record Objective(String id, ObjectiveType type, String target, int amount, String description) {

    public boolean matches(ObjectiveType type, String target) {
        return this.type == type && this.target.equalsIgnoreCase(target);
    }
}
