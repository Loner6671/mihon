package mihon.domain.blacklist.service

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Instant

@Execution(ExecutionMode.CONCURRENT)
class BlacklistMatcherTest {

    private val epoch = Instant.fromEpochMilliseconds(0)

    private fun manga(
        title: String,
        source: Long = 1L,
        url: String = "/manga/$title",
        author: String? = null,
        artist: String? = null,
    ): Manga = Manga.create().copy(
        title = title,
        source = source,
        url = url,
        author = author,
        artist = artist,
    )

    private fun rule(
        type: BlacklistRuleType,
        value: String,
        sourceId: Long? = null,
        remoteUrl: String? = null,
    ): BlacklistRule = BlacklistRule(
        id = 1L,
        type = type,
        value = value,
        normalizedValue = BlacklistMatcher.normalize(value),
        sourceId = sourceId,
        remoteUrl = remoteUrl,
        createdAt = epoch,
    )

    @Test
    fun `exact title blocks same title across sources but keeps edition variants intact`() {
        val matcher = BlacklistMatcher(
            listOf(rule(BlacklistRuleType.EXACT_TITLE, "海贼王 全彩版", sourceId = 1L, remoteUrl = "/op-color")),
        )

        // Matches same title on another source with full-width/space differences
        matcher.matches(manga("海贼王  全彩版", source = 2L, url = "/other")) shouldBe true
        // Does NOT accidentally block the original manga
        matcher.matches(manga("海贼王", source = 2L, url = "/op")) shouldBe false
        // Does NOT accidentally block another variant
        matcher.matches(manga("海贼王 剧场版", source = 2L, url = "/op-movie")) shouldBe false
        // Always matches the recorded source entry even if title changed
        matcher.matches(manga("One Piece Colored", source = 1L, url = "/op-color")) shouldBe true
    }

    @Test
    fun `exact title normalizes fullwidth punctuation and bracket spacing`() {
        val matcher = BlacklistMatcher(
            listOf(rule(BlacklistRuleType.EXACT_TITLE, "Re：从零开始（全彩版）")),
        )

        matcher.matches(manga("re:从零开始 (全彩版)", source = 99L)) shouldBe true
        matcher.matches(manga("Re:从零开始", source = 99L)) shouldBe false
    }

    @Test
    fun `title contains blocks base title and all related edition variants across sources`() {
        val matcher = BlacklistMatcher(
            listOf(rule(BlacklistRuleType.TITLE_CONTAINS, "间谍过家家")),
        )

        matcher.matches(manga("间谍过家家", source = 1L)) shouldBe true
        matcher.matches(manga("间谍过家家 全彩版", source = 2L)) shouldBe true
        matcher.matches(manga("间谍过家家（官方同人）", source = 3L)) shouldBe true
        matcher.matches(manga("电锯人", source = 1L)) shouldBe false
    }

    @Test
    fun `author rule blocks matching author or artist across sources with multi-creator splitting`() {
        val matcher = BlacklistMatcher(
            listOf(rule(BlacklistRuleType.AUTHOR, "尾田荣一郎")),
        )

        matcher.matches(manga("海贼王", source = 1L, author = "尾田荣一郎")) shouldBe true
        matcher.matches(manga("合作短篇", source = 2L, author = "鸟山明, 尾田荣一郎")) shouldBe true
        matcher.matches(manga("画集", source = 3L, author = "集英社", artist = "尾田荣一郎 / 某画师")) shouldBe true
        matcher.matches(manga("火影忍者", source = 1L, author = "岸本齐史")) shouldBe false
        matcher.matches(manga("未知作者", source = 1L, author = null)) shouldBe false
    }

    @Test
    fun `source entry rule only blocks the exact source and url`() {
        val matcher = BlacklistMatcher(
            listOf(rule(BlacklistRuleType.SOURCE_ENTRY, "同名漫画", sourceId = 10L, remoteUrl = "/a")),
        )

        matcher.matches(manga("同名漫画", source = 10L, url = "/a")) shouldBe true
        matcher.matches(manga("同名漫画", source = 20L, url = "/a")) shouldBe false
        matcher.matches(manga("同名漫画", source = 10L, url = "/b")) shouldBe false
    }

    @Test
    fun `extractBaseTitleSuggestion detects common edition suffixes`() {
        BlacklistMatcher.extractBaseTitleSuggestion("海贼王（全彩版）") shouldBe "海贼王"
        BlacklistMatcher.extractBaseTitleSuggestion("进击的巨人 彩漫版") shouldBe "进击的巨人"
        BlacklistMatcher.extractBaseTitleSuggestion("咒术回战 [无修版]") shouldBe "咒术回战"
        BlacklistMatcher.extractBaseTitleSuggestion("Bleach Official Colored") shouldBe "Bleach"
        BlacklistMatcher.extractBaseTitleSuggestion("海贼王") shouldBe null
    }

    @Test
    fun `splitAuthors deduplicates and preserves order across author and artist`() {
        BlacklistMatcher.splitAuthors("作者A、作者B", "作者B / 画师C")
            .shouldContainExactly("作者A", "作者B", "画师C")
    }
}
