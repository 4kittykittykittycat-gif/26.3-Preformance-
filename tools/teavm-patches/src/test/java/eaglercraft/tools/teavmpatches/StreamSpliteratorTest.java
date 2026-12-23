package eaglercraft.tools.teavmpatches;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Spliterator;
import org.junit.jupiter.api.Test;
import org.teavm.classlib.java.util.stream.impl.TSimpleStreamImpl;
import org.teavm.classlib.java.util.stream.impl.TSimpleStreamSpliterator;

/**
 * Runs the patched stream spliterator on the JVM. {@code tryAdvance} answered true after the last
 * element without giving one, so the game loaded the last mob of every chunk twice.
 */
class StreamSpliteratorTest {

    @Test
    void answersTrueOncePerElement() {
        List<String> given = new ArrayList<>();
        Spliterator<String> spliterator = new TSimpleStreamSpliterator<>(new Source<>(List.of("cow", "pig", "sheep")));

        int answers = 0;
        while (spliterator.tryAdvance(given::add)) {
            answers++;
        }

        assertThat(answers).isEqualTo(3);
        assertThat(given).containsExactly("cow", "pig", "sheep");
        assertThat(spliterator.tryAdvance(given::add)).isFalse();
    }

    @Test
    void anEmptyStreamHasNothingToGive() {
        assertThat(new TSimpleStreamSpliterator<>(new Source<>(List.of())).tryAdvance(element -> {}))
                .isFalse();
    }

    /** Finds out that it's empty only when asked for one more, as a filtered stream does. */
    private static final class Source<T> extends TSimpleStreamImpl<T> {
        private final List<T> elements;
        private int index;

        Source(List<T> elements) {
            this.elements = elements;
        }

        @Override
        public boolean next(java.util.function.Predicate<? super T> consumer) {
            while (index < elements.size()) {
                if (!consumer.test(elements.get(index++))) {
                    return true;
                }
            }
            return false;
        }
    }
}
