package pers.roinflam.kuvalich.compat.bettercombat;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeaponAttributesTest {
    private static final String[] MELEE = {"arca_titron", "caustacyst", "destreza_prime", "gram_prime", "guandao_prime",
            "kuva_ghoulsaw", "kuva_shildeg", "machete", "paracesis", "pennant", "prisma_veritux", "reaper_prime",
            "sancti_magistar", "vitrica"};

    @Test
    void everyMeleeWeaponNamesABetterCombatParent() throws Exception {
        for (String name : MELEE) {
            try (var in = getClass().getResourceAsStream("/data/kuvalich/weapon_attributes/" + name + ".json")) {
                assertNotNull(in, name);
                var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(root.get("parent").getAsString().startsWith("bettercombat:"), name);
            }
        }
    }
}
