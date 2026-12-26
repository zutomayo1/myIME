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
import androidx.compose.ui.draw.drawBehind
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
import com.kingzcheung.xime.ui.settings.BackdropGlassKind
import com.kingzcheung.xime.ui.settings.backdropGlass
import com.kingzcheung.xime.ui.settings.flClashRegularRim
import com.kingzcheung.xime.ui.settings.rememberFlClashRegularTint

/**
 * 流光色板：暖中性玻璃（象牙白／石墨）配低饱和焦糖强调色，不再使用会染蓝整套玻璃的冷蓝基底。
 */
internal object M3VibrantPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF4F0E9),
        onSurface = c(0xFF231F1A),
        onSurfaceVariant = c(0xFF6B6258),
        outline = c(0xFF83796D),
        outlineVariant = c(0xFFDDD5CA),
        primary = c(0xFF8A5524),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFF6DFC7),
        onPrimaryContainer = c(0xFF4F2C0C),
        secondaryContainer = c(0xFFEFE3D3),
        onSecondaryContainer = c(0xFF4D4133),
        card = c(0xFFFFFEFB),
        cardBorder = c(0xFFE8E0D5),
        field = c(0xFFF0EBE3),
        inset = c(0xFFF0EBE3),
        nav = c(0xFFFAF7F2),
        pageBackground = c(0xFFF4F0E9),
        error = c(0xFFBA1A1A),
        cardCorner = 24.dp,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        sectionSpacing = 18.dp,
        trailingValueRows = true,
        brandGradient = listOf(c(0xFFC28C55), c(0xFFE0BE96)),
        accentPalette = listOf(
            SettingsAccent(c(0xFFF2DFC8), c(0xFF714419)),
            SettingsAccent(c(0xFFE8E1CE), c(0xFF4E4A25)),
            SettingsAccent(c(0xFFF1D9CF), c(0xFF743326)),
            SettingsAccent(c(0xFFE3DCCF), c(0xFF554A3C)),
        ),
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF121110),
        onSurface = c(0xFFECE7E0),
        onSurfaceVariant = c(0xFFA9A198),
        outline = c(0xFF8A8176),
        outlineVariant = c(0xFF38332E),
        primary = c(0xFFE7C39A),
        onPrimary = c(0xFF483018),
        primaryContainer = c(0xFF604225),
        onPrimaryContainer = c(0xFFF3D7B7),
        secondaryContainer = c(0xFF433B33),
        onSecondaryContainer = c(0xFFEADFD2),
        card = c(0xFF1B1917),
        cardBorder = c(0xFF322E29),
        field = c(0xFF25221F),
        inset = c(0xFF25221F),
        nav = c(0xFF1B1917),
        pageBackground = c(0xFF121110),
        error = c(0xFFFFB4AB),
        cardCorner = 24.dp,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        sectionSpacing = 18.dp,
        trailingValueRows = true,
        brandGradient = listOf(c(0xFFB08D69), c(0xFF8C7761)),
        accentPalette = listOf(
            SettingsAccent(c(0xFF493726), c(0xFFF0D4B4)),
            SettingsAccent(c(0xFF3E3B28), c(0xFFEAE1BF)),
            SettingsAccent(c(0xFF4C2E29), c(0xFFF2D1C7)),
            SettingsAccent(c(0xFF413A31), c(0xFFE6DBCB)),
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
        surfaceContainerLowest = c(0xFF0D0C0B),
        surfaceContainerLow = c(0xFF1B1917),
        surfaceContainer = c(0xFF1E1C1A),
        surfaceContainerHigh = c(0xFF25221F),
        surfaceContainerHighest = c(0xFF2F2B27),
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
        surfaceContainerLow = c(0xFFFAF7F2),
        surfaceContainer = c(0xFFF4F0E9),
        surfaceContainerHigh = c(0xFFEEEAE3),
        surfaceContainerHighest = c(0xFFE7E1D8),
        error = light.error,
    )
}

/**
 * 流光：设置中心的主风格。
 * 骨架和其它风格不同——页头是渐变玻璃横幅，分组是带亮边的玻璃面板，
 * 分组标题是玻璃胶囊标签，行标题更大、面板圆角更大。
 */
internal class M3VibrantStyle : M3StyleBase() {
    override val id = SettingsStyleId.M3_VIBRANT

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3VibrantPalette.dark else M3VibrantPalette.light

    /** 页头：渐变玻璃横幅，只放页标题与副标题。 */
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
                    .backdropGlass(fill = tokens.card, dark = tokens.dark, kind = BackdropGlassKind.Surface, corner = 28.dp)
                    .clip(shape)
                    .border(1.dp, tokens.cardBorder, shape)
                    .padding(18.dp),
            ) {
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

    /** 流光顶部条：滚动后出现的玻璃条，和子页面顶栏同一套。 */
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
                .backdropGlass(fill = tokens.card, dark = tokens.dark, kind = BackdropGlassKind.Surface, corner = 0.dp)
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
        val regularFill = rememberFlClashRegularTint(tokens.dark)
        val shape = RoundedCornerShape(tokens.cardCorner)
        Column(
            modifier = modifier
                .flClashRegularRim(corner = tokens.cardCorner, dark = tokens.dark, enabled = tokens.glassSurfaces)
                .backdropGlass(fill = regularFill, dark = tokens.dark, kind = BackdropGlassKind.RegularSurface, corner = tokens.cardCorner)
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
                .backdropGlass(fill = tokens.card, dark = tokens.dark, kind = BackdropGlassKind.Surface, corner = 0.dp)
                .border(0.5.dp, tokens.cardBorder, edge),
        ) {
            TopAppBar(
                title = { title() },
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
    val backdropGlassState = remember {
        mutableStateOf(com.kingzcheung.xime.settings.BackdropGlassPreferences.read(context))
    }
    val backdropGlassPreviewState = remember { mutableStateOf(backdropGlassState.value) }
    val applyBackdropGlass = remember(context, backdropGlassState, backdropGlassPreviewState) {
        { next: com.kingzcheung.xime.settings.BackdropGlassConfig, persist: Boolean ->
            val safe = next.sanitized()
            backdropGlassPreviewState.value = safe
            if (persist) {
                if (backdropGlassState.value != safe) backdropGlassState.value = safe
                com.kingzcheung.xime.settings.BackdropGlassPreferences.write(context, safe)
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
        com.kingzcheung.xime.ui.settings.LocalBackdropGlassConfigState provides backdropGlassState,
        com.kingzcheung.xime.ui.settings.LocalBackdropGlassPreviewConfigState provides backdropGlassPreviewState,
        com.kingzcheung.xime.ui.settings.LocalBackdropGlassApply provides applyBackdropGlass,
    ) {
        MaterialTheme(colorScheme = scheme) {
            style.Root {
                // 视觉回退：页面环境层捕获会让深色玻璃整体发暗、边亮心黑，像陷进背景。
                // 恢复每块玻璃自身的冰蓝/淡紫柔光底图，保持浮起的亮面层次；捕获模块保留供实验接入。
                Box(Modifier.fillMaxSize().background(tokens.pageBackground)) {
                    content()
                }
            }
        }
    }
}
