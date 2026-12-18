package org.example.mirrorchyan_ops.ui.common

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * 主题 [MotionScheme] 内部的 spring 都没有显式 visibilityThreshold，vectorize 时会退回到
 * `Spring.DefaultDisplacementThreshold`（0.01）。这个值对透明度、缩放这类 0..1 的量是合理的，
 * 但对像素单位的 IntOffset / IntSize 来说意味着「衰减到 0.01px 才算结束」：肉眼早已静止，
 * 动画却还在逐帧驱动重排与合成，这正是转场和列表动画发涩、拖尾的来源。
 *
 * 这里保留主题给出的 dampingRatio / stiffness，只把收敛阈值换成该类型对应的 1px，
 * 因此手感仍是 expressive，只是尾巴不再空转。
 */
private fun <T> FiniteAnimationSpec<T>.withThreshold(threshold: T): FiniteAnimationSpec<T> {
    val spring = this as? SpringSpec<T> ?: return this
    return SpringSpec(spring.dampingRatio, spring.stiffness, threshold)
}

/**
 * 从主题的 [MotionScheme] 解析出的 M3E 动效 spec 集合。
 *
 * 应用在主题中启用了 `MotionScheme.expressive()`，自定义动画统一从这里取 spec，
 * 不在各处硬编码时长或 spring 参数，保证同屏动效节奏一致。
 *
 * 转场分两类，用错会明显掉帧：
 * - [screenTransform]：整屏或固定尺寸容器之间的切换，不做尺寸动画；
 * - [contentTransform]：原地内容替换且高度确实会变，需要平滑的尺寸过渡。
 */
@Stable
class M3Motion internal constructor(scheme: MotionScheme) {
    val defaultSpatial: FiniteAnimationSpec<Float> = scheme.defaultSpatialSpec()
    val fastSpatial: FiniteAnimationSpec<Float> = scheme.fastSpatialSpec()
    val defaultEffects: FiniteAnimationSpec<Float> = scheme.defaultEffectsSpec()
    val fastEffects: FiniteAnimationSpec<Float> = scheme.fastEffectsSpec()

    val defaultSpatialOffset: FiniteAnimationSpec<IntOffset> =
        scheme.defaultSpatialSpec<IntOffset>().withThreshold(IntOffset.VisibilityThreshold)
    val fastSpatialOffset: FiniteAnimationSpec<IntOffset> =
        scheme.fastSpatialSpec<IntOffset>().withThreshold(IntOffset.VisibilityThreshold)
    val defaultSpatialSize: FiniteAnimationSpec<IntSize> =
        scheme.defaultSpatialSpec<IntSize>().withThreshold(IntSize.VisibilityThreshold)

    /**
     * 固定尺寸容器之间的转场（整屏切换、顶栏文案、按钮内容）。
     *
     * 显式关掉 sizeTransform：这些容器前后尺寸一致，挂上 size 动画只会让容器每帧重新测量并
     * 带动父级重排，而退场内容还要与新内容叠在一起绘制，是整屏转场里最贵的一项开销。
     */
    fun screenTransform(
        enter: EnterTransition,
        exit: ExitTransition,
    ): ContentTransform = ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        sizeTransform = null,
    )

    /**
     * 原地内容替换：尺寸变化走 spatial spec，且不裁剪内容。
     * 仅在前后内容高度确实不同、又需要平滑过渡时使用。
     */
    fun contentTransform(
        enter: EnterTransition,
        exit: ExitTransition,
    ): ContentTransform = ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        sizeTransform = SizeTransform(clip = false) { _, _ -> defaultSpatialSize },
    )

    /** 横向转场入场：从尾部（右）或头部（左）轻微滑入并淡入。 */
    fun horizontalEnter(fromEnd: Boolean): EnterTransition {
        val direction = if (fromEnd) 1 else -1
        return slideInHorizontally(
            animationSpec = defaultSpatialOffset,
            initialOffsetX = { width -> direction * width / 10 },
        ) + fadeIn(animationSpec = defaultEffects)
    }

    /** 横向转场退场：向尾部（右）或头部（左）轻微滑出并淡出。 */
    fun horizontalExit(toEnd: Boolean): ExitTransition {
        val direction = if (toEnd) 1 else -1
        return slideOutHorizontally(
            animationSpec = fastSpatialOffset,
            targetOffsetX = { width -> direction * width / 10 },
        ) + fadeOut(animationSpec = fastEffects)
    }

    /** 整屏横向切换：前进时新屏从右侧进入，旧屏向左让出。 */
    fun horizontalScreen(fromEnd: Boolean): ContentTransform = screenTransform(
        enter = horizontalEnter(fromEnd = fromEnd),
        exit = horizontalExit(toEnd = !fromEnd),
    )

    /** 原地内容切换：淡入淡出并平滑过渡尺寸。 */
    fun fadeThrough(): ContentTransform = contentTransform(
        enter = fadeIn(animationSpec = defaultEffects),
        exit = fadeOut(animationSpec = fastEffects),
    )

    /** 原地内容切换但容器尺寸固定：只有淡入淡出，不触发重排。 */
    fun crossFade(): ContentTransform = screenTransform(
        enter = fadeIn(animationSpec = defaultEffects),
        exit = fadeOut(animationSpec = fastEffects),
    )
}

@Composable
fun rememberM3Motion(): M3Motion {
    val scheme = MaterialTheme.motionScheme
    return remember(scheme) { M3Motion(scheme) }
}

/** 让 LazyColumn / LazyRow 条目的出现、消失和位置变化沿用主题动效。 */
fun LazyItemScope.m3AnimateItem(
    motion: M3Motion,
    modifier: Modifier = Modifier,
): Modifier = modifier.animateItem(
    fadeInSpec = motion.defaultEffects,
    placementSpec = motion.defaultSpatialOffset,
    fadeOutSpec = motion.fastEffects,
)
