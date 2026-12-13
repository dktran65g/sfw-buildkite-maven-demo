package io.github.dktran65g.sfwdemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.Gson;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class StatsTest {

    @Test
    void computesStats() {
        Stats s = Stats.of("3,1,2");
        assertEquals(3, s.count());
        assertEquals(6.0, s.sum());
        assertEquals(2.0, s.mean());
        assertEquals(List.of(1.0, 2.0, 3.0), s.sorted());
    }

    @Test
    void skipsEmptyParts() {
        assertEquals(2, Stats.of("1,,2,").count());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {",", "1,x"})
    void rejectsBadInput(String raw) {
        assertThrows(IllegalArgumentException.class, () -> Stats.of(raw));
    }

    @Test
    void serializesWithGson() {
        assertEquals("{\"count\":1,\"sum\":5.0,\"mean\":5.0,\"sorted\":[5.0]}", new Gson().toJson(Stats.of("5")));
    }

    @Test
    void readsQueryParam() {
        assertEquals("3,1,2", App.queryParam("a=b&n=3%2C1%2C2", "n"));
        assertNull(App.queryParam("a=b", "n"));
        assertNull(App.queryParam(null, "n"));
    }
}
