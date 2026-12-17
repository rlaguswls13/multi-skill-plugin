package com.msp.sql.matpath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MaterializedPathHelperTest {

    @Test
    void buildsPathsAndChecksAncestry() {
        var helper = new MaterializedPathHelper();
        String root = helper.rootPath("org");
        String eng = helper.childPath(root, "eng");
        String be = helper.childPath(eng, "backend");

        assertEquals("/org/eng/backend/", be);
        assertEquals(2, helper.depth(be));
        assertEquals(List.of("org", "eng", "backend"), helper.segments(be));
        assertTrue(helper.isDescendant(root, be));
        assertFalse(helper.isDescendant(be, root));
        assertEquals("/org/eng/%", helper.subtreeLikePattern(eng));
    }

    @Test
    void reparentsSubtreeNodesCleanly() {
        var helper = new MaterializedPathHelper();
        String moved = helper.reparent("/org/eng/backend/api/", "/org/eng/backend/", "/org/platform/");
        assertEquals("/org/platform/backend/api/", moved);
    }

    @Test
    void rejectsInvalidSegmentsAndPaths() {
        var helper = new MaterializedPathHelper("/");
        assertThrows(IllegalArgumentException.class, () -> helper.rootPath("a/b"));
        assertThrows(IllegalArgumentException.class, () -> helper.depth("org/eng"));
    }
}
