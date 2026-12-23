package eaglercraft.tools.teavmpatches;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.teavm.classlib.impl.tz.DateTimeZone;
import org.teavm.classlib.impl.tz.DateTimeZoneProvider;

/**
 * The zone used when TeaVM's zone data doesn't know the browser's: a name the JDK takes too, with the
 * browser's offset.
 */
class TimeZoneTest {

    @ParameterizedTest
    @CsvSource({"0, GMT", "-300, GMT-05:00", "330, GMT+05:30", "-570, GMT-09:30", "840, GMT+14:00"})
    void namesAFixedZoneAsTheJdkDoes(int minutes, String id) {
        DateTimeZone zone = DateTimeZoneProvider.fixedZone(minutes);
        assertThat(zone.getID()).isEqualTo(id);
        assertThat(zone.getOffset(0)).isEqualTo(minutes * 60_000);
        assertThat(ZoneId.of(id).getRules().getOffset(java.time.Instant.EPOCH).getTotalSeconds())
                .isEqualTo(minutes * 60);
    }
}
