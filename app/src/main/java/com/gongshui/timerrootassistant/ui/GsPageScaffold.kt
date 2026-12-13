package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography

/** The gap between the top of the window and the title of a page. */
internal val GsPageTopGap = 20.dp

/** The gap between the title and the line under it. */
internal val GsPageSubtitleGap = 6.dp

/** The gap between the title block and the navigation capsule. */
internal val GsPageCapsuleGap = 22.dp

/** The gap between the capsule and the first block of a page. */
internal val GsPageContentGap = 30.dp

/** The size of a page title. */
internal val GsPageTitleSize = 34.sp

/**
 * The skeleton every page stands on.
 *
 * One place decides where the title stands, how far the capsule sits from it
 * and how much air the first block gets.  Three pages that each keep their
 * own spacing drift apart, and a page that is a little too tight at the top
 * and a little too tight at the bottom is the same page twice.
 *
 * The blocks of the page are numbered as they are composed, so the title is
 * always the first one and the text of a page always leaves and arrives in
 * the same order.
 */
@Composable
internal fun GsPageScaffold(
    title: String,
    subtitle: String?,
    navigation: @Composable () -> Unit,
    padding: PaddingValues,
    stagger: GsStaggerScope,
    titleSize: TextUnit = GsPageTitleSize,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = GlasmioTheme.colors
    val compact = rememberGsLayout() == GsLayout.Compact
    // The blocks of the page are numbered again for every composition, so
    // they keep their order when the page hands over.
    stagger.restart()

    // The title and the capsule are the page's navigation, not its content.
    // A capsule that scrolls away is a navigation that disappears as soon as
    // the page is longer than the window, so on a phone they stand still and
    // only the text below them scrolls.  A tablet keeps the title scrolling:
    // its capsule lives in the toolbar and its window is too short to spare
    // the room.
    val header: @Composable () -> Unit = {
        stagger.block {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = GsPageTopGap),
            ) {
                Text(
                    text = title,
                    fontFamily = gsDisplayFont(),
                    fontWeight = FontWeight.Black,
                    fontSize = titleSize,
                    letterSpacing = (-1.2).sp,
                    // The line height follows the size of the title.  A fixed line
                    // box would cut the wordmark in half on one page and
                    // leave the other page loose.
                    lineHeight = titleSize * 1.18f,
                    color = colors.content,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(GsPageSubtitleGap))
                    Text(
                        text = subtitle,
                        style = IosTypography.caption1.copy(letterSpacing = 0.4.sp),
                        color = colors.secondaryContent,
                    )
                }
            }
        }
        if (compact) {
            // The capsule keeps its place and its bubble while the page hands
            // over to the next one, so it is not faded with the text of the
            // page.
            Spacer(Modifier.height(GsPageCapsuleGap))
            navigation()
        }
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val frame = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(padding)
            .padding(bottom = gsPageBottomPadding())
        if (compact) {
            Column(frame) {
                header()
                Spacer(Modifier.height(GsPageContentGap))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    content()
                }
            }
        } else {
            Column(frame.verticalScroll(rememberScrollState())) {
                header()
                Spacer(Modifier.height(GsPageContentGap))
                content()
            }
        }
    }
}
