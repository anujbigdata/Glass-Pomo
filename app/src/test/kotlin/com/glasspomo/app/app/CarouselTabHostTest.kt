package com.glasspomo.app.app

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

class CarouselTabHostTest {

    private enum class TestTab {
        STOPWATCH,
        STATS,
        SETTINGS,
    }

    private val orderedTabs = listOf(TestTab.STOPWATCH, TestTab.STATS, TestTab.SETTINGS)

    @Test
    fun `selecting the active incoming tab is a no-op`() {
        val step = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.STOPWATCH, TestTab.STATS, direction = 1),
            progress = 0.5f,
            target = TestTab.STATS,
            tabs = orderedTabs,
        )

        assertThat(step).isNull()
    }

    @Test
    fun `moving forward sets positive direction from left to right`() {
        val step = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.STOPWATCH, TestTab.STOPWATCH, direction = 1),
            progress = 1f,
            target = TestTab.STATS,
            tabs = orderedTabs,
        )

        assertThat(step).isNotNull()
        assertThat(step!!.pair).isEqualTo(
            CarouselPair(outgoing = TestTab.STOPWATCH, incoming = TestTab.STATS, direction = 1),
        )
        assertThat(step.startProgress).isEqualTo(0f)
    }

    @Test
    fun `moving backward sets negative direction from right to left`() {
        val step = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.SETTINGS, TestTab.SETTINGS, direction = 1),
            progress = 1f,
            target = TestTab.STOPWATCH,
            tabs = orderedTabs,
        )

        assertThat(step).isNotNull()
        assertThat(step!!.pair).isEqualTo(
            CarouselPair(outgoing = TestTab.SETTINGS, incoming = TestTab.STOPWATCH, direction = -1),
        )
        assertThat(step.startProgress).isEqualTo(0f)
    }

    @Test
    fun `reversing mid-flight swaps pair and preserves exact pixel offset`() {
        val step = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.STOPWATCH, TestTab.STATS, direction = 1),
            progress = 0.35f,
            target = TestTab.STOPWATCH,
            tabs = orderedTabs,
        )

        assertThat(step).isNotNull()
        assertThat(step!!.pair).isEqualTo(
            CarouselPair(outgoing = TestTab.STATS, incoming = TestTab.STOPWATCH, direction = -1),
        )
        assertThat(step.startProgress).isEqualTo(0.65f)
    }

    @Test
    fun `chaining before midpoint anchors outgoing while after midpoint anchors incoming`() {
        val earlyChain = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.STOPWATCH, TestTab.STATS, direction = 1),
            progress = 0.25f,
            target = TestTab.SETTINGS,
            tabs = orderedTabs,
        )
        assertThat(earlyChain!!.pair).isEqualTo(
            CarouselPair(outgoing = TestTab.STOPWATCH, incoming = TestTab.SETTINGS, direction = 1),
        )
        assertThat(earlyChain.startProgress).isEqualTo(0f)

        val lateChain = resolveNextCarouselTransition(
            current = CarouselPair(TestTab.STOPWATCH, TestTab.STATS, direction = 1),
            progress = 0.75f,
            target = TestTab.SETTINGS,
            tabs = orderedTabs,
        )
        assertThat(lateChain!!.pair).isEqualTo(
            CarouselPair(outgoing = TestTab.STATS, incoming = TestTab.SETTINGS, direction = 1),
        )
        assertThat(lateChain.startProgress).isEqualTo(0f)
    }
}
