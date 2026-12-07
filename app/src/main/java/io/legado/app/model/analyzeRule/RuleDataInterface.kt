package io.legado.app.model.analyzeRule

import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import java.util.concurrent.ConcurrentHashMap

fun parseVariableMap(variable: String?): ConcurrentHashMap<String, String> {
    val map = ConcurrentHashMap<String, String>()
    if (variable.isNullOrBlank()) return map
    GSON.fromJsonObject<Map<String?, String?>>(variable).getOrNull()?.forEach { (k, v) ->
        if (k != null && v != null) {
            map[k] = v
        }
    }
    return map
}

interface RuleDataInterface {

    /**
     * 必须使用线程安全容器：渐进式目录加载 / 预下载 / 缓存服务会让多条规则的 JS
     * 并发读写同一个实例的 variableMap，普通 HashMap 会触发 CME 或静默丢数据。
     */
    val variableMap: ConcurrentHashMap<String, String>

    fun putVariable(key: String, value: String?): Boolean {
        val keyExist = variableMap.containsKey(key)
        return when {
            value == null -> {
                variableMap.remove(key)
                putBigVariable(key, null)
                keyExist
            }

            value.length < 10000 -> {
                putBigVariable(key, null)
                variableMap[key] = value
                true
            }

            else -> {
                variableMap.remove(key)
                putBigVariable(key, value)
                keyExist
            }
        }
    }

    fun putBigVariable(key: String, value: String?)

    fun getVariable(key: String): String {
        return variableMap[key] ?: getBigVariable(key) ?: ""
    }

    fun getBigVariable(key: String): String?

}