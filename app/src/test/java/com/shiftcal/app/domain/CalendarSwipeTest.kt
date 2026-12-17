package com.shiftcal.app.domain

import com.shiftcal.app.domain.calendar.CalendarSwipe
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 左右滑动翻页的判定。
 *
 * 重点验证手势共存：未达 slop 不判定、纵向占优归滚动、
 * 横向占优才翻页，且方向与系统桌面一致（向左滑看下一页）。
 */
class CalendarSwipeTest {

    private val slop = 20f
    private val threshold = 216f // 72dp @3x

    // ---------- 主轴判定 ----------

    @Test
    fun `位移未达 slop 时不判定`() {
        assertEquals(
            CalendarSwipe.Axis.UNDECIDED,
            CalendarSwipe.axis(10f, 8f, slop),
        )
    }

    @Test
    fun `纯水平位移判定为横向`() {
        assertEquals(
            CalendarSwipe.Axis.HORIZONTAL,
            CalendarSwipe.axis(60f, 5f, slop),
        )
    }

    @Test
    fun `纯纵向位移判定为纵向`() {
        assertEquals(
            CalendarSwipe.Axis.VERTICAL,
            CalendarSwipe.axis(4f, 80f, slop),
        )
    }

    @Test
    fun `斜向拖动归纵向滚动`() {
        // 水平虽超过 slop，但没有明显占优，交给外层滚动
        assertEquals(
            CalendarSwipe.Axis.VERTICAL,
            CalendarSwipe.axis(50f, 40f, slop),
        )
    }

    @Test
    fun `水平占优才锁定横向`() {
        // 水平 > 纵向 × 1.5
        assertEquals(
            CalendarSwipe.Axis.HORIZONTAL,
            CalendarSwipe.axis(75f, 40f, slop),
        )
    }

    @Test
    fun `纵向刚好为水平的两倍时归纵向`() {
        assertEquals(
            CalendarSwipe.Axis.VERTICAL,
            CalendarSwipe.axis(40f, 80f, slop),
        )
    }

    @Test
    fun `负方向位移同样按绝对值判定`() {
        assertEquals(
            CalendarSwipe.Axis.HORIZONTAL,
            CalendarSwipe.axis(-60f, -5f, slop),
        )
        assertEquals(
            CalendarSwipe.Axis.VERTICAL,
            CalendarSwipe.axis(-5f, -60f, slop),
        )
    }

    // ---------- 翻页方向 ----------

    @Test
    fun `向左滑看下一页`() {
        assertEquals(1, CalendarSwipe.direction(-threshold, threshold))
    }

    @Test
    fun `向右滑看上一页`() {
        assertEquals(-1, CalendarSwipe.direction(threshold, threshold))
    }

    @Test
    fun `未达阈值不翻页`() {
        assertEquals(0, CalendarSwipe.direction(-threshold + 1f, threshold))
        assertEquals(0, CalendarSwipe.direction(threshold - 1f, threshold))
        assertEquals(0, CalendarSwipe.direction(0f, threshold))
    }

    @Test
    fun `恰好达到阈值即翻页`() {
        assertEquals(1, CalendarSwipe.direction(-216f, 216f))
        assertEquals(-1, CalendarSwipe.direction(216f, 216f))
    }
}
