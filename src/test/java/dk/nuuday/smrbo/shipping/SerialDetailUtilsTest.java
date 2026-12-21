package dk.nuuday.smrbo.shipping;

import dk.nuuday.smrbo.shipping.utils.SerialDetailUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SerialDetailUtilsTest {

    @Test
    void testIsValidImei() {
        assertFalse(SerialDetailUtils.isValidImei("12345566777"));
        assertTrue(SerialDetailUtils.isValidImei("356955887016967"));
    }

    private final List<String> validIccNumbers = List.of(
        "89450133120328310047",
        "89450143070219020569",
        "89450133130819305828",
        "89450120220404037723",
        "89450100940708010829",
        "89450120220404047227",
        "89450130140221024738",
        "89450153080227043237",
        "89450109010601618689",
        "89450120220404033144",
        "89450143040316668529",
        "89450143070219020619",
        "89450133120710598860",
        "89450143070219044080",
        "89450100940901006194",
        "89450143070219008184",
        "89450133120703113529",
        "89450130131204181520",
        "89450120220404007056",
        "89450133110928215845",
        "89450120220404049181",
        "89450143070219064856");

    @Test
    void testIsValidIcc() {
        for (var icc : validIccNumbers) {
            assertTrue(SerialDetailUtils.isValidIcc(icc));
        }
    }
}
