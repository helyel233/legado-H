package com.script

import com.script.rhino.RhinoScriptEngine
import org.htmlunit.corejs.javascript.Context
import org.htmlunit.corejs.javascript.NativeObject
import org.htmlunit.corejs.javascript.ScriptableObject
import org.htmlunit.corejs.javascript.TopLevel

/**
 * 脚本求值作用域：根标准对象的 isolate（对齐上游 TopLevel.createIsolate 范式）。
 * 顶层声明和注入绑定保留在当前作用域。
 */
class ScriptBindings : TopLevel(newIsolateGlobal()) {

    init {
        copyBuiltins(root, false)
        copyAssociatedValue(root)
    }

    /**
     * 把本作用域挂到 [parent] 之下：父层定义（jsLib/CryptoJS 共享库或
     * 全新标准对象）对本作用域可读，写入仍落本作用域。
     */
    fun chainTo(parent: TopLevel) {
        copyBuiltins(parent, false)
        copyAssociatedValue(parent)
        globalThis.prototype = parent.globalThis
    }

    operator fun set(key: String, value: Any?) {
        // 用 Context.javaToJS 而不是 wrapFactory.wrap(..., TypeInfo.NONE)：
        // 后者在默认 javaPrimitiveWrap=true 下会把 Java String/Number/Boolean
        // 包成 NativeJavaObject，导致 JS 里 typeof 变成 "object"，
        // 使 `typeof result === 'string'` 等书源规则判断失败（对齐 Legado_Max）。
        Context.enter()
        try {
            put(key, this, Context.javaToJS(value, this))
        } finally {
            Context.exit()
        }
    }

    fun put(key: String, value: Any?): Any? {
        val old = get(key, this)
        set(key, value)
        return old
    }

    fun putAll(map: Map<out String, Any?>) {
        map.forEach { (k, v) -> set(k, v) }
    }

    fun put(key: String, value: Any?, @Suppress("UNUSED_PARAMETER") scope: ScriptableObject?) {
        set(key, value)
    }

    companion object {

        private val root: TopLevel by lazy {
            RhinoScriptEngine.initialize()
            val cx = Context.enter()
            try {
                cx.initStandardObjects()
            } finally {
                Context.exit()
            }
        }

        private fun newIsolateGlobal(): ScriptableObject {
            val global = NativeObject()
            global.prototype = root.globalThis
            global.parentScope = null
            global.put("globalThis", global, global)
            global.setAttributes("globalThis", ScriptableObject.DONTENUM)
            global.put("global", global, global)
            global.setAttributes("global", ScriptableObject.DONTENUM)
            return global
        }
    }
}
