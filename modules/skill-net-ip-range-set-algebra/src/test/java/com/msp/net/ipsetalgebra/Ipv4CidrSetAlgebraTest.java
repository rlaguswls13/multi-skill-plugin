package com.msp.net.ipsetalgebra;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Ipv4CidrSetAlgebraTest {

    @Test
    void coalescesAdjacentAndOverlappingCidrsIntoMinimalBlocks() {
        List<String> coalesced = Ipv4CidrSetAlgebra.coalesce(List.of(
                "10.0.1.0/24",
                "10.0.0.0/24",
                "10.0.0.128/25",
                "10.0.0.5"
        ));
        assertEquals(List.of("10.0.0.0/23"), coalesced);
        assertEquals(512L, Ipv4CidrSetAlgebra.totalAddressCount(coalesced));
    }

    @Test
    void computesUnionOfDisjointAndAdjacentSets() {
        List<String> union = Ipv4CidrSetAlgebra.union(
                List.of("192.168.0.0/25", "10.0.0.0/24"),
                List.of("192.168.0.128/25", "172.16.0.0/16")
        );
        assertEquals(List.of("10.0.0.0/24", "172.16.0.0/16", "192.168.0.0/24"), union);
    }

    @Test
    void computesIntersectionOfOverlappingSets() {
        List<String> inter = Ipv4CidrSetAlgebra.intersection(
                List.of("10.0.0.0/16", "192.168.1.0/24"),
                List.of("10.0.2.0/24", "10.0.3.0/24", "192.168.1.128/25")
        );
        assertEquals(List.of("10.0.2.0/23", "192.168.1.128/25"), inter);
    }

    @Test
    void computesDifferenceSubtractingSubnetsFromParentBlock() {
        List<String> diff = Ipv4CidrSetAlgebra.difference(
                List.of("10.0.0.0/24"),
                List.of("10.0.0.0/25", "10.0.0.255")
        );
        assertEquals(List.of(
                "10.0.0.128/26",
                "10.0.0.192/27",
                "10.0.0.224/28",
                "10.0.0.240/29",
                "10.0.0.248/30",
                "10.0.0.252/31",
                "10.0.0.254/32"
        ), diff);
        assertEquals(127L, Ipv4CidrSetAlgebra.totalAddressCount(diff));
    }

    @Test
    void computesSymmetricDifferenceAndComplement() {
        List<String> sym = Ipv4CidrSetAlgebra.symmetricDifference(
                List.of("10.0.0.0/24"),
                List.of("10.0.0.128/24") // normalized to 10.0.0.0/24 -> identical!
        );
        assertTrue(sym.isEmpty());

        List<String> sym2 = Ipv4CidrSetAlgebra.symmetricDifference(
                List.of("10.0.0.0/24"),
                List.of("10.0.0.128/25", "10.0.1.0/24")
        );
        assertEquals(List.of("10.0.0.0/25", "10.0.1.0/24"), sym2);

        List<String> comp = Ipv4CidrSetAlgebra.complement(List.of("0.0.0.0/1"));
        assertEquals(List.of("128.0.0.0/1"), comp);
    }

    @Test
    void checksContainmentAndSubsetRelations() {
        List<String> allowList = List.of("10.0.0.0/22", "192.168.10.0/24");
        assertTrue(Ipv4CidrSetAlgebra.contains(allowList, "10.0.3.254"));
        assertFalse(Ipv4CidrSetAlgebra.contains(allowList, "10.0.4.0"));
        assertTrue(Ipv4CidrSetAlgebra.isSubset(List.of("10.0.1.0/24", "192.168.10.5"), allowList));
        assertFalse(Ipv4CidrSetAlgebra.isSubset(List.of("10.0.0.0/21"), allowList));
    }

    @Test
    void rejectsInvalidCidrsAndNullInputs() {
        assertThrows(NullPointerException.class, () -> Ipv4CidrSetAlgebra.coalesce(null));
        assertThrows(IllegalArgumentException.class, () -> Ipv4CidrSetAlgebra.coalesce(List.of("10.0.0.1/33")));
        assertThrows(IllegalArgumentException.class, () -> Ipv4CidrSetAlgebra.coalesce(List.of("10.0.01.1/24")));
        assertThrows(IllegalArgumentException.class, () -> Ipv4CidrSetAlgebra.coalesce(List.of("not-an-ip")));
    }
}
