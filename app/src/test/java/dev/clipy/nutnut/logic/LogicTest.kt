package dev.clipy.nutnut.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelativePathTest {
    @Test
    fun normalizesSegments() {
        assertEquals("", normalizeRelativePath(""))
        assertEquals("", normalizeRelativePath("."))
        assertEquals("a/b", normalizeRelativePath("a/b"))
        assertEquals("a/b", normalizeRelativePath("a\\b"))
        assertEquals("a/b", normalizeRelativePath("./a//b"))
        assertEquals("b", normalizeRelativePath("a/../b"))
        assertEquals("a/b", normalizeRelativePath("a/./b"))
    }

    @Test
    fun rejectsEscape() {
        assertNull(normalizeRelativePath(".."))
        assertNull(normalizeRelativePath("../x"))
        assertNull(normalizeRelativePath("a/../../b"))
        assertNull(normalizeRelativePath("/etc/passwd"))
        assertNull(normalizeRelativePath("~/secret"))
    }
}

class VersionCompareTest {
    @Test
    fun comparesNumericParts() {
        assertFalse(isRemoteNewer("0.1.0", "v0.1.0"))
        assertTrue(isRemoteNewer("0.1.0", "v0.1.1"))
        assertFalse(isRemoteNewer("0.1.0", "v0.0.9"))
        assertTrue(isRemoteNewer("0.1.0", "v0.2"))
        assertTrue(isRemoteNewer("0.9.0", "v0.10.0"))
        assertFalse(isRemoteNewer("0.1.0", "not-a-version"))
        assertFalse(isRemoteNewer("1.0.0", "v1.0.0-beta"))
    }
}

class SseParserTest {
    @Test
    fun reassemblesSplitDataLines() {
        val parser = SseParser()
        val out = mutableListOf<String>()
        parser.append("data: {\"a\"") { out.add(it) }
        parser.append(":1}\n\ndata: [DONE]\n") { out.add(it) }
        assertEquals(listOf("{\"a\":1}", "[DONE]"), out)
    }

    @Test
    fun ignoresNonDataLines() {
        val parser = SseParser()
        val out = mutableListOf<String>()
        parser.append("event: message\ndata: hi\n\n") { out.add(it) }
        assertEquals(listOf("hi"), out)
    }
}

class EndpointChecksTest {
    @Test
    fun acceptsHttpAndHttps() {
        assertNull(validateProvider("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", "sk"))
        assertNull(validateProvider("Ollama", "http://192.168.1.5:11434/v1", "llama3.2", ""))
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            chatCompletionsUrl("https://api.openai.com/v1/"),
        )
    }

    @Test
    fun rejectsBadUrls() {
        assertEquals(FieldError.UrlScheme, validateProvider("a", "ftp://example.com", "m", ""))
        assertEquals(FieldError.UrlScheme, validateProvider("a", "https://", "m", ""))
        assertEquals(FieldError.UrlHost, validateProvider("a", "https:///workspace", "m", ""))
        assertEquals(FieldError.UrlBlank, validateProvider("a", "  ", "m", ""))
        assertEquals(FieldError.UrlQuery, validateProvider("a", "https://example.com/v1?k=1", "m", ""))
        assertEquals(FieldError.NameBlank, validateProvider(" ", "https://example.com", "m", ""))
        assertEquals(FieldError.ModelBlank, validateProvider("a", "https://example.com", " ", ""))
        assertEquals(FieldError.KeyInvalid, validateProvider("a", "https://example.com", "m", "a\nb"))
    }
}

class SingleReplaceTest {
    @Test
    fun replacesOnce() {
        val result = applySingleReplace("alpha beta", "beta", "gamma")
        assertEquals(ReplaceResult.Ok("alpha gamma"), result)
    }

    @Test
    fun rejectsMissingOrRepeated() {
        assertEquals(ReplaceResult.NotFound, applySingleReplace("alpha", "beta", "gamma"))
        assertEquals(ReplaceResult.Ambiguous, applySingleReplace("aa", "a", "b"))
        assertEquals(ReplaceResult.EmptyOld, applySingleReplace("aa", "", "b"))
    }
}

class LineSliceTest {
    @Test
    fun numbersLines() {
        val text = sliceLines("one\ntwo\nthree", offset = 2, limit = 1)
        assertEquals("2| two\n（尚有 1 行）", text)
    }
}

class TranscriptWindowTest {
    @Test
    fun dropsOrphanToolLines() {
        val lines = (1..5).map { TranscriptLine(role = "user", content = "u$it") } +
            listOf(
                TranscriptLine(role = "tool", content = "result", toolCallId = "c1"),
                TranscriptLine(role = "user", content = "next"),
            )
        val trimmed = trimTranscript(lines, limit = 2)
        assertEquals(listOf("user"), trimmed.map { it.role })
        assertEquals("next", trimmed.single().content)
    }
}

class TextDecodeTest {
    @Test
    fun rejectsNulAndBadUtf8() {
        assertEquals("你好", decodeUtf8Text("你好".toByteArray()))
        assertNull(decodeUtf8Text(byteArrayOf(0x68, 0x00, 0x69)))
        assertNull(decodeUtf8Text(byteArrayOf(0xFF.toByte())))
    }
}
