package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.QyinGlassKind
import com.kingzcheung.xime.ui.settings.qyinGlass

/**
 * Material 3 Vibrant 色板：seed #2F7CF6，由 material-color-utilities 生成
 * （SchemeVibrant，light / dark 两套）。设置中心的默认风格。
 */
internal object M3VibrantPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF4F4F9),
        onSurface = c(0xFF191C24),
        onSurfaceVariant = c(0xFF5C6170),
        outline = c(0xFF7C8090),
        outlineVariant = c(0xFFD9DCE7),
        primary = c(0xFF005AC4),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFD8E2FF),
        onPrimaryContainer = c(0xFF004396),
        secondaryContainer = c(0xFFE0E0FF),
        onSecondaryContainer = c(0xFF414465),
        card = c(0xFFFFFFFF),
        cardBorder = c(0xFFE6E8F0),
        field = c(0xFFECEEF5),
        inset = c(0xFFECEEF5),
        nav = c(0xFFF7F8FC),
        pageBackground = c(0xFFF4F4F9),
        error = c(0xFFBA1A1A),
        cardCorner = 24.dp,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        sectionSpacing = 18.dp,
        trailingValueRows = true,
        brandGradient = listOf(c(0xFF2F7CF6), c(0xFF7B5BF0)),
        accentPalette = listOf(
            SettingsAccent(c(0xFFD8E2FF), c(0xFF004396)),
            SettingsAccent(c(0xFFE7DEFF), c(0xFF4A3AA8)),
            SettingsAccent(c(0xFFD3F0F5), c(0xFF00505E)),
            SettingsAccent(c(0xFFFFE2D0), c(0xFF8A3B12)),
        ),
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF0E1118),
        onSurface = c(0xFFE6E8F0),
        onSurfaceVariant = c(0xFF9CA1B0),
        outline = c(0xFF7C8191),
        outlineVariant = c(0xFF2E323D),
        primary = c(0xFFAEC6FF),
        onPrimary = c(0xFF002E6B),
        primaryContainer = c(0xFF004396),
        onPrimaryContainer = c(0xFFD8E2FF),
        secondaryContainer = c(0xFF3E4260),
        onSecondaryContainer = c(0xFFDDE1FF),
        card = c(0xFF171A22),
        cardBorder = c(0xFF2C3240),
        field = c(0xFF20242E),
        inset = c(0xFF20242E),
        nav = c(0xFF171A22),
        pageBackground = c(0xFF0E1118),
        error = c(0xFFFFB4AB),
        cardCorner = 24.dp,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        sectionSpacing = 18.dp,
        trailingValueRows = true,
        brandGradient = listOf(c(0xFF4C8DFF), c(0xFF9C7BFF)),
        accentPalette = listOf(
            SettingsAccent(c(0xFF1E3A6B), c(0xFFCFE0FF)),
            SettingsAccent(c(0xFF33285C), c(0xFFE3D6FF)),
            SettingsAccent(c(0xFF12414A), c(0xFFB6EAF5)),
            SettingsAccent(c(0xFF5A2A12), c(0xFFFFD9C2)),
        ),
    )

    fun scheme(isDark: Boolean): ColorScheme = if (isDark) darkColorScheme(
        primary = dark.primary,
        onPrimary = dark.onPrimary,
        primaryContainer = dark.primaryContainer,
        onPrimaryContainer = dark.onPrimaryContainer,
        secondaryContainer = dark.secondaryContainer,
        onSecondaryContainer = dark.onSecondaryContainer,
        surface = dark.surface,
        onSurface = dark.onSurface,
        surfaceVariant = dark.inset,
        onSurfaceVariant = dark.onSurfaceVariant,
        outline = dark.outline,
        outlineVariant = dark.outlineVariant,
        surfaceContainerLowest = c(0xFF0A0D13),
        surfaceContainerLow = c(0xFF171A22),
        surfaceContainer = c(0xFF1A1D26),
        surfaceContainerHigh = c(0xFF20242E),
        surfaceContainerHighest = c(0xFF292D38),
        error = dark.error,
    ) else lightColorScheme(
        primary = light.primary,
        onPrimary = light.onPrimary,
        primaryContainer = light.primaryContainer,
        onPrimaryContainer = light.onPrimaryContainer,
        secondaryContainer = light.secondaryContainer,
        onSecondaryContainer = light.onSecondaryContainer,
        surface = light.surface,
        onSurface = light.onSurface,
        surfaceVariant = light.inset,
        onSurfaceVariant = light.onSurfaceVariant,
        outline = light.outline,
        outlineVariant = light.outlineVariant,
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFF8F8FC),
        surfaceContainer = c(0xFFF1F2F7),
        surfaceContainerHigh = c(0xFFECEEF5),
        surfaceContainerHighest = c(0xFFE5E8F0),
        error = light.error,
    )
}

/**
 * 流光：设置中心的主风格。
 * 骨架和其它风格不同——页头是品牌主视觉（渐变 + Zuto 标识 + 页标题 + 风格徽章），
 * 分组是带亮边的玻璃面板，分组标题是玻璃胶囊标签，行标题更大、面板圆角更大。
 */
internal class M3VibrantStyle : M3StyleBase() {
    override val id = SettingsStyleId.M3_VIBRANT

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3VibrantPalette.dark else M3VibrantPalette.light

    /** 品牌主视觉头：渐变玻璃横幅 + Zuto 标识 + 页标题 + 副标题 + 当前风格徽章。 */
    @Composable
    override fun Header(title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        val shape = RoundedCornerShape(28.dp)
        val gradient = if (tokens.brandGradient.isNotEmpty()) tokens.brandGradient else listOf(tokens.primary, tokens.primary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.headerTop, bottom = tokens.headerBottom),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            gradient.map { it.copy(alpha = if (tokens.dark) 0.26f else 0.16f) },
                        )
                    )
                    .qyinGlass(fill = tokens.card, dark = tokens.dark, kind = QyinGlassKind.Surface, corner = 28.dp)
                    .clip(shape)
                    .border(1.dp, tokens.cardBorder, shape)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(gradient)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Z",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Zuto",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            color = tokens.onSurface,
                        )
                        Text(
                            "Zuto 输入法",
                            fontSize = 11.5.sp,
                            color = tokens.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(tokens.secondaryContainer)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            LocalSettingsStyle.current.id.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = tokens.onSecondaryContainer,
                        )
                    }
                }
                Spacer(Modifier.size(14.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = tokens.pageTitleSize.sp,
                        fontWeight = tokens.pageTitleWeight,
                        letterSpacing = tokens.pageTitleLetterSpacing.sp,
                    ),
                    color = tokens.onSurface,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = tokens.pageSubtitleSize.sp),
                    color = tokens.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    /** 流光顶部条：滚动后出现的玻璃条 + 品牌标识，和子页面顶栏同一套。 */
    @Composable
    override fun HomeTopBar(listState: LazyListState, title: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(140), label = "vibrant-home-bar")
        if (progress <= 0.02f) return
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.card.copy(alpha = 0.86f * progress))
                .qyinGlass(fill = tokens.card, dark = tokens.dark, kind = QyinGlassKind.Surface, corner = 0.dp)
                .drawBehind {
                    drawLine(
                        color = tokens.cardBorder.copy(alpha = 0.9f * progress),
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBar)
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(20.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.onSurface.copy(alpha = progress),
                    maxLines = 1,
                )
            }
        }
    }

    /** 流光分组：带亮边的玻璃面板，比默认卡片更大更圆。 */
    @Composable
    override fun GroupSurface(
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        val tokens = LocalSettingsTokens.current
        val shape = RoundedCornerShape(tokens.cardCorner)
        Column(
            modifier = modifier
                .qyinGlass(fill = tokens.card, dark = tokens.dark, kind = QyinGlassKind.Surface, corner = tokens.cardCorner)
                .clip(shape)
                .border(1.dp, tokens.cardBorder, shape),
            content = content,
        )
    }

    /** 流光子页面顶栏：玻璃条 + 品牌标识，和首页的品牌主视觉连成一套。 */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun TopBar(
        title: @Composable () -> Unit,
        modifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        colors: TopAppBarColors,
        scrollBehavior: TopAppBarScrollBehavior?,
    ) {
        val tokens = LocalSettingsTokens.current
        val edge = RoundedCornerShape(0.dp)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(tokens.card.copy(alpha = 0.96f), tokens.card.copy(alpha = 0.72f)),
                    )
                )
                .qyinGlass(fill = tokens.card, dark = tokens.dark, kind = QyinGlassKind.Surface, corner = 0.dp)
                .border(0.5.dp, tokens.cardBorder, edge),
        ) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark(20.dp)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f, fill = false)) { title() }
                    }
                },
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors.copy(containerColor = Color.Transparent),
                scrollBehavior = scrollBehavior,
            )
        }
    }

    /** 流光分组标题：玻璃胶囊小标签。 */
    @Composable
    override fun SectionHeader(title: String, modifier: Modifier) {
        val tokens = LocalSettingsTokens.current
        Box(
            modifier = modifier.padding(top = 10.dp, bottom = tokens.sectionBottom, start = 2.dp, end = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(tokens.secondaryContainer)
                    .padding(horizontal = 11.dp, vertical = 4.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = tokens.sectionTitleSize.sp,
                        fontWeight = tokens.sectionTitleWeight,
                        letterSpacing = tokens.sectionTitleLetterSpacing.sp,
                    ),
                    color = tokens.onSecondaryContainer,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
    }
}

/** 品牌标识：渐变圆角方块 + Z 字标。 */
@Composable
private fun BrandMark(size: Dp) {
    val tokens = LocalSettingsTokens.current
    val gradient = if (tokens.brandGradient.isNotEmpty()) tokens.brandGradient else listOf(tokens.primary, tokens.primary)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Z",
            color = Color.White,
            fontSize = (size.value * 0.56f).sp,
            fontWeight = FontWeight.Black,
        )
    }
}

val LocalSettingsStyle = staticCompositionLocalOf<SettingsStyle> {
    SettingsStyles.byId(SettingsStyleId.M3_VIBRANT)
}

/** 设置中心入口：读取用户选的风格，提供 tokens 与控制入口，并把 MaterialTheme 配色也换成该风格的色板。 */
@Composable
fun SettingsStyleHost(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selected by remember {
        mutableStateOf(SettingsStyleId.from(com.kingzcheung.xime.settings.SettingsPreferences.getSettingsStyle(context)))
    }
    val style = SettingsStyles.byId(selected)
    val tokens = style.tokens(dark)
    val scheme = remember(style.id, dark) { style.colorScheme(dark) }
    // 只持有状态对象、不在这里读取具体值：拖动玻璃参数时只有预览区重绘，松手提交后再刷新正式控件。
    val qyinGlassState = remember {
        mutableStateOf(com.kingzcheung.xime.settings.QyinGlassPreferences.read(context))
    }
    val qyinGlassPreviewState = remember { mutableStateOf(qyinGlassState.value) }
    val applyQyinGlass = remember(context, qyinGlassState, qyinGlassPreviewState) {
        { next: com.kingzcheung.xime.settings.QyinGlassConfig, persist: Boolean ->
            val safe = next.sanitized()
            qyinGlassPreviewState.value = safe
            if (persist) {
                if (qyinGlassState.value != safe) qyinGlassState.value = safe
                com.kingzcheung.xime.settings.QyinGlassPreferences.write(context, safe)
            }
        }
    }
    CompositionLocalProvider(
        LocalSettingsTokens provides tokens,
        LocalSettingsStyle provides style,
        LocalSettingsStyleController provides { id ->
            com.kingzcheung.xime.settings.SettingsPreferences.setSettingsStyle(context, id.id)
            selected = id
        },
        com.kingzcheung.xime.ui.settings.LocalQyinGlassConfigState provides qyinGlassState,
        com.kingzcheung.xime.ui.settings.LocalQyinGlassPreviewConfigState provides qyinGlassPreviewState,
        com.kingzcheung.xime.ui.settings.LocalQyinGlassApply provides applyQyinGlass,
    ) {
        MaterialTheme(colorScheme = scheme) {
            style.Root {
                Box(Modifier.fillMaxSize().background(tokens.pageBackground)) {
                    content()
                }
            }
        }
    }
}
