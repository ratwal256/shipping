package dk.nuuday.smrbo.shipping;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static dk.nuuday.smrbo.shipping.services.BasketService.getNextOrderTime;
import static org.assertj.core.api.Assertions.assertThat;

class BasketServiceTest {

    @Test
    void testGetNextOrderDate() {

        var mondayMorning = LocalDateTime.of(2023, 3, 20, 8, 0, 0);
        assertThat(getNextOrderTime(mondayMorning)).isEqualTo(LocalDateTime.of(2023, 3, 20, 21, 0, 0));

        var mondayAfternoon = LocalDateTime.of(2023, 3, 20, 21, 1, 0);
        assertThat(getNextOrderTime(mondayAfternoon)).isEqualTo(LocalDateTime.of(2023, 3, 21, 21, 0, 0));

        var tuesday = LocalDateTime.of(2023, 3, 21, 20, 0, 0);
        assertThat(getNextOrderTime(tuesday)).isEqualTo(LocalDateTime.of(2023, 3, 21, 21, 0, 0));

        var wednesday = LocalDateTime.of(2023, 3, 22, 14, 0, 0);
        assertThat(getNextOrderTime(wednesday)).isEqualTo(LocalDateTime.of(2023, 3, 22, 21, 0, 0));

        var thursday = LocalDateTime.of(2023, 3, 23, 20, 0, 0);
        assertThat(getNextOrderTime(thursday)).isEqualTo(LocalDateTime.of(2023, 3, 23, 21, 0, 0));

        var friday = LocalDateTime.of(2023, 3, 24, 20, 0, 0);
        assertThat(getNextOrderTime(friday)).isEqualTo(LocalDateTime.of(2023, 3, 26, 21, 0, 0));

        var saturday = LocalDateTime.of(2023, 3, 25, 14, 0, 0);
        assertThat(getNextOrderTime(saturday)).isEqualTo(LocalDateTime.of(2023, 3, 26, 21, 0, 0));

        var sunday = LocalDateTime.of(2023, 3, 26, 14, 0, 0);
        assertThat(getNextOrderTime(sunday)).isEqualTo(LocalDateTime.of(2023, 3, 26, 21, 0, 0));
    }

}
