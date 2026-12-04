package io.legado.app.help.http

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxySpecParserTest {

    @Test
    fun parsesHttpAndSocksWithOptionalAuth() {
        assertEquals(
            ParsedProxySpec("http", "127.0.0.1", 7890),
            parseProxySpec("http://127.0.0.1:7890")
        )
        assertEquals(
            ParsedProxySpec("socks", "proxy.example.com", 1080, "alice", "p@ss@word"),
            parseProxySpec("SOCKS5://proxy.example.com:1080@alice@p@ss@word")
        )
    }

    @Test
    fun parsesIpv6Host() {
        assertEquals(
            ParsedProxySpec("http", "::1", 7890),
            parseProxySpec("http://[::1]:7890")
        )
        assertEquals(
            ParsedProxySpec("socks", "2001:db8::1", 1080, "u", "p"),
            parseProxySpec("socks5://[2001:db8::1]:1080@u@p")
        )
    }

    @Test
    fun rejectsInvalidSpecsAndPorts() {
        assertNull(parseProxySpec(""))
        assertNull(parseProxySpec("ftp://127.0.0.1:21"))
        assertNull(parseProxySpec("http://127.0.0.1:0"))
        assertNull(parseProxySpec("http://127.0.0.1:65536"))
        assertNull(parseProxySpec("http://127.0.0.1"))
    }
}
