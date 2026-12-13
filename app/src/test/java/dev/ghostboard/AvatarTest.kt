package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AvatarTest {
    @Test fun encodeDecodeRoundTrip() {
        val a = Avatar(5, 7, 3, -1, 1, 2, 9, 4)
        assertEquals(a.encode(), Avatar.decode(a.encode())!!.encode())
    }

    @Test fun decodeRejectsJunkAndClamps() {
        assertNull(Avatar.decode(null)); assertNull(Avatar.decode("")); assertNull(Avatar.decode("1,2,3"))
        val big = Avatar.decode("999,999,999,999,999,999,999,999")!!
        assertEquals(Avatar.HEADS - 1, big.head); assertEquals(Avatar.CLOTH.size - 1, big.cloth)
    }

    @Test fun randomIsAlwaysValid() {
        val r = java.util.Random(1)
        repeat(500) { val a = Avatar.random(r); assertNotNull(Avatar.decode(a.encode())); assertEquals(a.encode(), Avatar.decode(a.encode())!!.encode()) }
    }

    /** The counts in Avatar must match the parts in the asset, and every pose must name a real face. */
    @Test fun assetMatchesCounts() {
        val names = HashMap<String, MutableList<String>>()
        File("src/main/assets/peeps.txt").forEachLine { l -> if (l.startsWith("part ")) l.split(' ', limit = 3).let { names.getOrPut(it[1]) { ArrayList() }.add(it[2]) } }
        assertEquals(Avatar.HEADS, names["head"]!!.size); assertEquals(Avatar.FACES, names["face"]!!.size)
        assertEquals(Avatar.BEARDS, names["beard"]!!.size); assertEquals(Avatar.GLASSES, names["accessories"]!!.size)
        assertEquals(Avatar.MASKS, names["mask"]!!.size); assertEquals(1, names["body"]!!.size)
        for (p in Stickers.POSES) assertTrue("${p.id} uses ${p.face}", p.face in names["face"]!!)
        assertEquals(Stickers.POSES.size, Stickers.POSES.map { it.id }.toSet().size)
    }
}
