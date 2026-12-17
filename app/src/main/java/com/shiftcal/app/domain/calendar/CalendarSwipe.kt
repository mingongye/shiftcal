package com.shiftcal.app.domain.calendar

import kotlin.math.abs

/**
 * 左右滑动切换的判定。
 *
 * 日历主体同时存在四种手势：纵向滚动、格子点击、双指捏合、左右滑动。
 * 判定必须把「左右滑动」与另外三种区分开，否则会吞掉滚动或点击：
 *
 * - 位移未超过触控 slop 时不判定，单击与轻微抖动不受影响；
 * - 水平位移需明显占优才锁定为横向滑动，斜向拖动仍交给纵向滚动；
 * - 锁定为横向后才接管事件，纵向滚动一旦锁定就不再插手的原则由调用方保证。
 */
object CalendarSwipe {

    /** 手势主轴。 */
    enum class Axis { UNDECIDED, HORIZONTAL, VERTICAL }

    /** 水平位移至少是纵向位移的该倍数，才认定是左右滑动。 */
    const val HORIZONTAL_DOMINANCE = 1.5f

    /**
     * 判定手势主轴。
     *
     * @param totalDx 自按下起累计的水平位移（px）
     * @param totalDy 自按下起累计的纵向位移（px）
     * @param slop 触控 slop（px）
     */
    fun axis(totalDx: Float, totalDy: Float, slop: Float): Axis = when {
        // 还没超出抖动范围：不判定，点击与滚动都不受影响
        abs(totalDx) < slop && abs(totalDy) < slop -> Axis.UNDECIDED
        abs(totalDx) > abs(totalDy) * HORIZONTAL_DOMINANCE -> Axis.HORIZONTAL
        else -> Axis.VERTICAL
    }

    /**
     * 滑动方向。
     *
     * 向左滑（内容跟手向左）看下一页，向右滑看上一页 —— 与系统桌面翻页一致。
     *
     * @return `1` 下一页、`-1` 上一页、`0` 未达阈值不切换
     */
    fun direction(totalDx: Float, threshold: Float): Int = when {
        totalDx <= -threshold -> 1
        totalDx >= threshold -> -1
        else -> 0
    }
}
