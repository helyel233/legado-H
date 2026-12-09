/*
 * Copyright (c) 2005, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */
package com.script.rhino

import org.htmlunit.corejs.javascript.ClassShutter
import org.htmlunit.corejs.javascript.Context
import org.htmlunit.corejs.javascript.Scriptable
import org.htmlunit.corejs.javascript.VarScope
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.lang.reflect.Member
import java.util.Collections

/**
 * This class prevents script access to certain sensitive classes.
 * Note that this class checks over and above SecurityManager. i.e., although
 * a SecurityManager would pass, class shutter may still prevent access.
 *
 * @author A. Sundararajan
 * @since 1.6
 */
object RhinoClassShutter : ClassShutter {

    private val hostObjectClassAccess = ThreadLocal<Set<String>>()

    private val protectedClassNamesMatcher by lazy {
        listOf(
            "java.lang.Class",
            "java.lang.ClassLoader",
            "java.net.URLClassLoader",
            "java.lang.Runtime",
            "java.lang.ProcessBuilder",
            "java.lang.ProcessImpl",
            "java.lang.UNIXProcess",
            "java.io.File",
            "java.io.FileDescriptor",
            "java.io.FileInputStream",
            "java.io.FileOutputStream",
            "java.io.PrintStream",
            "java.io.FileReader",
            "java.io.FileWriter",
            "java.io.PrintWriter",
            "java.io.UnixFileSystem",
            "java.io.RandomAccessFile",
            "java.io.ObjectInputStream",
            "java.io.ObjectOutputStream",
            "java.security.AccessController",
            "java.nio.file.Paths",
            "java.nio.file.Files",
            "java.nio.file.FileSystems",
            "java.util.Formatter",
            "sun.misc.Unsafe",
            "android.content.Intent",
            "android.provider.Settings",
            "android.app.ActivityThread",
            "android.app.AppGlobals",
            "android.os.Looper",
            "android.os.Process",
            "android.os.FileUtils",

            "cn.hutool.core.lang.JarClassLoader",
            "cn.hutool.core.lang.Singleton",
            "cn.hutool.core.util.RuntimeUtil",
            "cn.hutool.core.util.ClassLoaderUtil",
            "cn.hutool.core.util.ReflectUtil",
            "cn.hutool.core.util.SerializeUtil",
            "cn.hutool.core.util.ClassUtil",
            "org.htmlunit.corejs.javascript.DefiningClassLoader",
            "org.htmlunit.corejs.javascript.NestedScriptScope",
            "org.mozilla.javascript.DefiningClassLoader",
            "io.legado.app.data.AppDatabase",
            "io.legado.app.data.AppDatabase_Impl",
            "io.legado.app.data.AppDatabaseKt",
            "io.legado.app.utils.ContextExtensionsKt",
            "androidx.core.content.FileProvider",
            "splitties.init.AppCtxKt",
            "okio.JvmSystemFileSystem",
            "okio.JvmFileHandle",
            "okio.NioSystemFileSystem",
            "okio.NioFileSystemFileHandle",
            "okio.Path",

            "android.system",
            "android.database",
            "androidx.sqlite.db",
            "androidx.room",
            "cn.hutool.core.io",
            "cn.hutool.core.bean",
            "cn.hutool.core.lang.reflect",
            "dalvik.system",
            "java.nio.file",
            "java.lang.reflect",
            "java.lang.invoke",
            "io.legado.app.data.dao",
            "com.script",
            "org.htmlunit.corejs",
            "org.mozilla",
            "sun",
            "libcore",
        ).let { ClassNameMatcher(it) }
    }

    private val systemClassProtectedName by lazy {
        Collections.unmodifiableSet(hashSetOf("load", "loadLibrary", "exit"))
    }

    private val protectedClasses by lazy {
        arrayOf(
            ClassLoader::class.java,
            Class::class.java,
            Member::class.java,
            Context::class.java,
            ObjectInputStream::class.java,
            ObjectOutputStream::class.java,
            okio.FileSystem::class.java,
            okio.FileHandle::class.java,
            okio.Path::class.java,
            android.content.Context::class.java,
        )
    }

    fun visibleToScripts(obj: Any): Boolean {
        when (obj) {
            is ClassLoader,
            is Class<*>,
            is Member,
            is Context,
            is ObjectInputStream,
            is ObjectOutputStream,
            is okio.FileSystem,
            is okio.FileHandle,
            is okio.Path,
            is android.content.Context -> return false
        }
        // java.nio.file.* 由下方类名黑名单（"java.nio.file"）拦截。
        // 这里不能直接引用 FileSystem/Path 类型：API<26 无 java.nio.file，
        // 且 nio desugar 未启用，ART 方法校验会因找不到类而抛 NoClassDefFoundError，
        // 导致书源 JS 在安卓7等低版本上无法运行、书打不开。
        val clazz = obj.javaClass
        val className = clazz.name
        if (visibleToScripts(className)) {
            return true
        }
        if (className.startsWith(LEGADO_PACKAGE_PREFIX) && !protectedClassNamesMatcher.match(className)) {
            return isLegadoHostBaseAllowed(clazz)
        }
        return false
    }

    private const val LEGADO_PACKAGE_PREFIX = "io.legado.app."

    // Explicit allowlist for io.legado.app.* classes legitimately bound to or used by book-source JS.
    // All other io.legado.app.* classes (FileUtils, SecurePrefs, AppConfig, LocalConfig, AppDatabase,
    // dao.*, api.controller.*, Backup/Restore, AppWebDav/AppCloudStorage, service.*, etc.) are blocked.
    private val legadoAllowedPackages = listOf(
        "io.legado.app.data.entities",
        "io.legado.app.model.analyzeRule",
    )

    private val legadoAllowedClasses = setOf(
        "io.legado.app.api.ReturnData",
        "io.legado.app.exception.NoStackTraceException",
        "io.legado.app.help.CacheManager",
        "io.legado.app.help.JsExtensions",
        "io.legado.app.help.ai.AiImageService\$AiImageJsSource",
        "io.legado.app.help.book.ParagraphRuleJsExtensions",
        "io.legado.app.help.crypto.SymmetricCryptoAndroid",
        "io.legado.app.help.http.CookieStore",
        "io.legado.app.help.http.StrResponse",
        "io.legado.app.help.http.dns.DnsScope",
        "io.legado.app.ui.login.SourceLoginJsExtensions",
        "io.legado.app.ui.main.ai.AiImageProviderConfig",
        "io.legado.app.ui.rss.read.RssJsExtensions",
        "io.legado.app.utils.ChineseUtils",
        "io.legado.app.utils.EncoderUtils",
        "io.legado.app.utils.HtmlFormatter",
        "io.legado.app.utils.InfoMap",
        "io.legado.app.utils.JsURL",
        "io.legado.app.utils.MD5Utils",
        "io.legado.app.utils.NetworkUtils",
        "io.legado.app.utils.StringUtils",
        "io.legado.app.utils.UrlUtil",
    )

    private val legadoAllowedHostBaseClasses = setOf(
        "io.legado.app.ui.login.SourceLoginJsExtensions",
    )

    private fun isLegadoHostBaseAllowed(clazz: Class<*>): Boolean {
        var current: Class<*>? = clazz.superclass
        while (current != null) {
            val superName = current.name
            if (protectedClassNamesMatcher.match(superName)) {
                return false
            }
            if (superName in legadoAllowedHostBaseClasses) {
                return true
            }
            current = current.superclass
        }
        return false
    }

    private fun isLegadoClassAllowed(fullClassName: String): Boolean {
        if (fullClassName in legadoAllowedClasses) {
            return true
        }
        val outerClassName = fullClassName.substringBefore('$')
        if (outerClassName != fullClassName && outerClassName in legadoAllowedClasses) {
            return true
        }
        return legadoAllowedPackages.any { pkg ->
            fullClassName.startsWith(pkg) && fullClassName.getOrNull(pkg.length) == '.'
        }
    }

    fun visibleToScripts(clazz: Class<*>): Boolean {
        protectedClasses.forEach {
            if (it.isAssignableFrom(clazz)) {
                return false
            }
        }
        return visibleToScripts(clazz.name)
    }

    fun <T> withHostObjectClassAccess(clazz: Class<*>, block: () -> T): T {
        val previous = hostObjectClassAccess.get().orEmpty()
        hostObjectClassAccess.set(previous + clazz.name)
        return try {
            block()
        } finally {
            if (previous.isEmpty()) {
                hostObjectClassAccess.remove()
            } else {
                hostObjectClassAccess.set(previous)
            }
        }
    }

    fun wrapJavaClass(scope: VarScope, javaClass: Class<*>): Scriptable {
        return when (javaClass) {
            System::class.java -> {
                ProtectedNativeJavaClass(scope, javaClass, systemClassProtectedName)
            }

            else -> ProtectedNativeJavaClass(scope, javaClass)
        }
    }

    override fun visibleToScripts(fullClassName: String): Boolean {
        if (protectedClassNamesMatcher.match(fullClassName)) {
            return false
        }
        if (fullClassName in hostObjectClassAccess.get().orEmpty()) {
            return true
        }
        if (fullClassName.startsWith(LEGADO_PACKAGE_PREFIX)) {
            return isLegadoClassAllowed(fullClassName)
        }
        return true
    }

}