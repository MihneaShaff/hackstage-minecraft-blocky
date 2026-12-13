package ro.nibiru.events.texts;

import static org.junit.jupiter.api.Assertions.*;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

class TextsTest {

    @Test
    void writesPlainLettersAndKeepsSymbols() {
        assertEquals("Kurtos, \"Plaja\" - 1-2... \u2605 \ue000", TextRules.plain("K\u00fcrt\u0151s, \u201ePlaj\u0103\u201d \u2014 1\u20132\u2026 \u2605 \ue000"));
        assertEquals("ORASUL", TextRules.plain("ORAS\u0326UL"));
    }

    @Test
    void replacesTheOldNames() {
        assertEquals("Bilet gratis la NEBUNIRU", TextRules.fix("Bilet gratis la NIBIRU"));
        assertEquals("STATIUNE DE LUX", TextRules.fix("ORA\u0218UL FESTIVAL"));
        assertEquals("Le transformi in bilete la NEBUNIRU, acces", TextRules.fix("Le transformi in bilete la festival, acces"));
        assertEquals("O statiune intreaga, online:", TextRules.fix("Un festival intreg, online:"));
        assertEquals("party-urile statiunii", TextRules.fix("party-urile festivalului"));
        assertEquals("Plaja, te rog! Scena mare (Arena A)", TextRules.fix("Beach, Please! Main Stage (Arena A)"));
        assertEquals("Welcome to the resort", TextRules.fix("Welcome to the festival"));
        assertEquals("scrie /nebuniru harta", TextRules.fix("scrie /nibiru harta"));
    }

    @Test
    void leavesNamesThatCodeReads() {
        for (String s : new String[]{"NEBUNIRU", "nibiru:food/pizza", "nibiru.events.admin", "nibiru_prop", "ro.nibiru.core",
                "http://127.0.0.1:25598/nibiru-pack.zip", "plugins/NibiruCore/x", "nibiru-core"}) {
            assertEquals(s, TextRules.fix(s));
        }
    }

    @Test
    void aFixedTextHasNothingLeftToFix() {
        for (String s : new String[]{"Festivalul NIBIRU", "FESTIVALUL FESTIVAL", "Festivaluri la festival", "Beach Please festival nibiru"}) {
            String once = TextRules.fix(s);
            assertEquals(once, TextRules.fix(once));
            assertFalse(once.toLowerCase().contains("festival"), once);
        }
    }

    @Test
    void fixesWordsInsideAGradientAndKeepsTheColours() {
        Component sign = MiniMessage.miniMessage().deserialize("<bold><gradient:#ff0000:#0000ff>FESTIVALUL NIBIRU</gradient></bold>\n<white>pune-\u021bi c\u0103\u0219tile");
        Component fixed = ComponentTexts.fix(sign);
        assertEquals("statiunea NEBUNIRU\npune-ti castile", ComponentTexts.read(fixed));
        assertTrue(fixed.children().size() > 10, "still a gradient");
        assertEquals(NamedTextColor.WHITE, fixed.children().getLast().color());
        assertSame(fixed, ComponentTexts.fix(fixed));
    }

    @Test
    void yamlKeepsKeysIdsCommentsAndLayout() {
        String yaml = """
                # Festivalul NIBIRU
                brands:
                  nibiru: {name: NIBIRU, color: '#FF4FD8', logo: "\\ue100"}   # nibiru
                  list: [nibiru, "nibiru:resort"]
                text: "<gray>\u201ePlaj\u0103\u201d: \\"da\\"</gray>"
                long: |
                  Bine ai venit
                  la festival
                after: 1
                """;
        YamlTexts.Result r = YamlTexts.fix(yaml);
        assertEquals("""
                # Festivalul NIBIRU
                brands:
                  nibiru: {name: "NEBUNIRU", color: '#FF4FD8', logo: "\\ue100"}   # nibiru
                  list: [nibiru, "nibiru:resort"]
                text: "<gray>\\"Plaja\\": \\"da\\"</gray>"
                long: |
                  Bine ai venit
                  la NEBUNIRU
                after: 1
                """, r.text());
        assertEquals(3, r.changes().size());
        assertEquals(3, r.changes().getFirst().line());
        assertTrue(YamlTexts.fix(r.text()).changes().isEmpty());
    }

    @Test
    void readsJsonLines() {
        assertEquals("{\"title\":\"30% la biletul NEBUNIRU\",\"code\":\"NBR-1\"}",
                YamlTexts.fix("{\"title\":\"30% la biletul NIBIRU\",\"code\":\"NBR-1\"}").text());
    }
}
