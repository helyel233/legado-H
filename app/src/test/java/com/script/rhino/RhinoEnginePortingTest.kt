package com.script.rhino

import com.script.ScriptBindings
import com.script.ScriptException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class RhinoEnginePortingTest {

    @Test
    fun `bindings expose injected values to evaluated scripts`() {
        val scope = ScriptBindings()
        scope["injectedValue"] = "available"

        assertEquals("available", RhinoScriptEngine.eval("injectedValue", scope))
    }

    @Test
    fun `injected primitives keep javascript typeof`() {
        val scope = ScriptBindings()
        scope["text"] = "available"
        scope["count"] = 3
        scope["flag"] = true

        assertEquals("string", RhinoScriptEngine.eval("typeof text", scope))
        assertEquals("number", RhinoScriptEngine.eval("typeof count", scope))
        assertEquals("boolean", RhinoScriptEngine.eval("typeof flag", scope))
        assertEquals("available".length, RhinoScriptEngine.eval("text.length", scope))
    }

    @Test
    fun `runtime error includes source context and line marker`() {
        val script = """
            var a = 1;
            var b = unknownVar + 1;
            var c = 3;
        """.trimIndent()
        try {
            RhinoScriptEngine.eval(script)
            fail("Expected ScriptException")
        } catch (e: ScriptException) {
            val msg = e.message.orEmpty()
            assertTrue("Expected Source context in message: $msg", msg.contains("Source context:"))
            assertTrue("Expected line 2 marker in message: $msg", msg.contains("> 2: var b = unknownVar + 1;"))
        }
    }

    @Test
    fun `compile syntax error includes source context and column caret`() {
        val script = "var ok = 1;\nvar broken = ;"
        try {
            RhinoScriptEngine.compile(script)
            fail("Expected ScriptException")
        } catch (e: ScriptException) {
            val msg = e.message.orEmpty()
            assertTrue("Expected Source context in message: $msg", msg.contains("Source context:"))
            assertTrue("Expected caret in message: $msg", msg.contains("^"))
        }
    }

    @Test
    fun `eval syntax error includes dynamic eval source context`() {
        try {
            RhinoScriptEngine.eval("eval('let doc = { get x: 1 }')")
            fail("Expected ScriptException")
        } catch (e: ScriptException) {
            val msg = e.message.orEmpty()
            assertTrue("Expected Source context in message: $msg", msg.contains("Source context:"))
            assertTrue("Expected eval line in message: $msg", msg.contains("> 1: let doc = { get x: 1 }"))
        }
    }

    @Test
    fun `new Function syntax error includes dynamic function source context`() {
        try {
            RhinoScriptEngine.eval("new Function('let doc = { get x: 1 }')")
            fail("Expected ScriptException")
        } catch (e: ScriptException) {
            val msg = e.message.orEmpty()
            assertTrue("Expected Source context in message: $msg", msg.contains("Source context:"))
            assertTrue("Expected function line in message: $msg", msg.contains("let doc = { get x: 1 }"))
        }
    }

    @Test
    fun `class shutter blocks htmlunit internal class loader and nested scope`() {
        assertFalse(RhinoClassShutter.visibleToScripts("org.htmlunit.corejs.javascript.DefiningClassLoader"))
        assertFalse(RhinoClassShutter.visibleToScripts("org.htmlunit.corejs.javascript.NestedScriptScope"))
    }

    @Test
    fun `bundled cryptojs computes MD5 and SHA256 under htmlunit rhino`() {
        val assetFile = listOf(
            File("src/main/assets/scripts/cryptojs.min.js"),
            File("app/src/main/assets/scripts/cryptojs.min.js"),
        ).firstOrNull { it.isFile } ?: return

        val scope = RhinoScriptEngine.getRuntimeScope(ScriptBindings())
        RhinoScriptEngine.eval(assetFile.readText(), scope)
        val md5 = RhinoScriptEngine.eval("CryptoJS.MD5('hello').toString()", scope)
        val sha256 = RhinoScriptEngine.eval("CryptoJS.SHA256('hello').toString()", scope)

        assertEquals("5d41402abc4b2a76b9719d911017c592", md5)
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", sha256)
    }
}
