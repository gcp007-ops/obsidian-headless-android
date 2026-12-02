package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class ConfigCategoriesTest {
    @Test public void removesCorePluginKeepingOthers() {
        assertEquals("app,core-plugin-data", ConfigCategories.withoutBlocked(Arrays.asList("app", "core-plugin", "core-plugin-data")));
    }
    @Test public void onlyCorePluginBecomesEmpty() {
        assertEquals("", ConfigCategories.withoutBlocked(Collections.singletonList("core-plugin")));
    }
    @Test public void nothingToDo() {
        assertNull(ConfigCategories.withoutBlocked(Arrays.asList("app", "core-plugin-data")));
        assertNull(ConfigCategories.withoutBlocked(Collections.emptyList()));
    }
}
