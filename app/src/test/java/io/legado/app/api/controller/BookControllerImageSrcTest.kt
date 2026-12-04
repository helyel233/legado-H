package io.legado.app.api.controller

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookControllerImageSrcTest {

    @Test
    fun rejectsLocalAndTraversalPaths() {
        assertFalse(BookController.isAllowedWebImageSrc(""))
        assertFalse(BookController.isAllowedWebImageSrc("/sdcard/DCIM/photo.jpg"))
        assertFalse(BookController.isAllowedWebImageSrc("file:///data/data/io.legado.app/files/a.png"))
        assertFalse(BookController.isAllowedWebImageSrc("content://media/external/images/1"))
        assertFalse(BookController.isAllowedWebImageSrc("../covers/secret.jpg"))
        assertFalse(BookController.isAllowedWebImageSrc("images/../../secret.jpg"))
    }

    @Test
    fun allowsRemoteAndRelativeBookImagePaths() {
        assertTrue(BookController.isAllowedWebImageSrc("https://cdn.example.com/img/1.jpg"))
        assertTrue(BookController.isAllowedWebImageSrc("images/chapter1/pic.png"))
        assertTrue(BookController.isAllowedWebImageSrc("data:image/png;base64,iVBORw0KGgo="))
    }
}
