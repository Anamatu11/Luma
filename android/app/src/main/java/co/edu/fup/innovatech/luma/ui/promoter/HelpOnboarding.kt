package co.edu.fup.innovatech.luma.ui.promoter

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentInd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.ui.components.FitToScreen
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBrush
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import co.edu.fup.innovatech.luma.ui.components.lumaHeaderBackdrop
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Navy = LumaPalette.Navy
private val MutedText = LumaPalette.Muted
private val DotInactive = Color(0xFFC9D2DB)

// Mismos colores de las variantes de la pantalla de resultado (F1.6).
private val AlertContainer = Color(0xFFFBE3E1)
private val AlertContent = Color(0xFF8C1D18)
private val CalmContainer = Color(0xFFE1F1E6)
private val CalmContent = Color(0xFF1D5B33)
private val NeutralContainer = Color(0xFFFFF1D6)
private val NeutralContent = Color(0xFF6B4A00)

private sealed interface HelpPage {
    /** Número del paso, o null en la bienvenida. */
    val step: Int?
    @get:StringRes val title: Int
    @get:StringRes val intro: Int

    data class Points(
        override val step: Int?,
        @StringRes override val title: Int,
        @StringRes override val intro: Int,
        val icon: ImageVector?,
        val points: List<Int>,
    ) : HelpPage

    data class Results(
        override val step: Int?,
        @StringRes override val title: Int,
        @StringRes override val intro: Int,
    ) : HelpPage
}

private val PAGES: List<HelpPage> = listOf(
    HelpPage.Points(
        step = null,
        title = R.string.help_welcome_title,
        intro = R.string.help_welcome_intro,
        icon = null,
        points = listOf(
            R.string.help_welcome_point_offline,
            R.string.help_welcome_point_equity,
            R.string.help_welcome_point_guidance,
            R.string.help_welcome_point_validation,
        ),
    ),
    HelpPage.Points(
        step = 1,
        title = R.string.help_consent_title,
        intro = R.string.help_consent_intro,
        icon = Icons.Outlined.Draw,
        points = listOf(
            R.string.help_consent_point_notice,
            R.string.help_consent_point_signature,
            R.string.help_consent_point_required,
        ),
    ),
    HelpPage.Points(
        step = 2,
        title = R.string.help_data_title,
        intro = R.string.help_data_intro,
        icon = Icons.Outlined.AssignmentInd,
        points = listOf(
            R.string.help_data_point_fields,
            R.string.help_data_point_age,
            R.string.help_data_point_name,
        ),
    ),
    HelpPage.Points(
        step = 3,
        title = R.string.help_photo_title,
        intro = R.string.help_photo_intro,
        icon = Icons.Outlined.PhotoCamera,
        points = listOf(
            R.string.help_photo_point_light,
            R.string.help_photo_point_center,
            R.string.help_photo_point_steady,
            R.string.help_photo_point_skin,
        ),
    ),
    HelpPage.Results(
        step = 4,
        title = R.string.help_result_title,
        intro = R.string.help_result_intro,
    ),
    HelpPage.Points(
        step = 5,
        title = R.string.help_offline_title,
        intro = R.string.help_offline_intro,
        icon = Icons.Outlined.CloudUpload,
        points = listOf(
            R.string.help_offline_point_saved,
            R.string.help_offline_point_sync,
            R.string.help_offline_point_pending,
        ),
    ),
    HelpPage.Points(
        step = 6,
        title = R.string.help_validation_title,
        intro = R.string.help_validation_intro,
        icon = Icons.Outlined.VerifiedUser,
        points = listOf(
            R.string.help_validation_point_in_review,
            R.string.help_validation_point_validated,
            R.string.help_validation_point_doubt,
        ),
    ),
)

/** Ayuda del Promotor: guía paso a paso del flujo de LUMA. */
@Composable
fun HelpOnboarding(onNewCase: () -> Unit, modifier: Modifier = Modifier) {
    val pagerState = rememberPagerState { PAGES.size }
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == PAGES.lastIndex

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LumaHeaderBrush)
                .padding(horizontal = 24.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.help_guide_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.help_page_counter, pagerState.currentPage + 1, PAGES.size),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { index ->
            PageContent(PAGES[index])
        }

        PageIndicator(count = PAGES.size, current = pagerState.currentPage)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (pagerState.currentPage > 0) {
                LumaSecondaryButton(
                    text = stringResource(R.string.help_previous),
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    modifier = Modifier.weight(1f),
                )
            }
            LumaPrimaryButton(
                text = when {
                    isLast -> stringResource(R.string.help_register_case)
                    pagerState.currentPage == 0 -> stringResource(R.string.help_start)
                    else -> stringResource(R.string.help_next)
                },
                onClick = {
                    if (isLast) {
                        onNewCase()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PageContent(page: HelpPage) {
    val icon = when (page) {
        is HelpPage.Results -> Icons.Outlined.FactCheck
        is HelpPage.Points -> page.icon
    }
    FitToScreen(modifier = Modifier.fillMaxSize()) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        if (icon == null) {
            // Bienvenida: título e introducción sobre el encabezado azul.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .lumaHeaderBackdrop(extendBelow = 40.dp)
                    .padding(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = Color.White,
                )
                Text(
                    stringResource(page.intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            // Pasos: el ícono queda montado sobre el borde curvo del encabezado.
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .lumaHeaderBackdrop(extendBelow = 52.dp),
            )
            IconBadge(icon)
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                page.step?.let {
                    Text(
                        stringResource(R.string.help_step, it).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Navy,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(page.intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            when (page) {
                is HelpPage.Points -> PointsCard(page.points)
                is HelpPage.Results -> ResultsCards()
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    }
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier.size(104.dp).lumaCard(CircleShape, elevation = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(72.dp).background(LumaHeaderBrush, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun PointsCard(points: List<Int>) {
    Column(
        modifier = Modifier.fillMaxWidth().lumaCard().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        points.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.size(24.dp).background(Navy, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(stringResource(point), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ResultsCards() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        ResultCard("A", stringResource(R.string.help_result_a_title), stringResource(R.string.help_result_a_guidance), AlertContainer, AlertContent)
        ResultCard("B", stringResource(R.string.help_result_b_title), stringResource(R.string.help_result_b_guidance), CalmContainer, CalmContent)
        ResultCard("C", stringResource(R.string.help_result_c_title), stringResource(R.string.help_result_c_guidance), NeutralContainer, NeutralContent)
        Text(
            stringResource(R.string.help_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

@Composable
private fun ResultCard(letter: String, title: String, guidance: String, container: Color, content: Color) {
    val description = stringResource(R.string.help_result_description, letter, title, guidance)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(content, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(guidance, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int) {
    val description = stringResource(R.string.help_page_description, current + 1, count)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "ancho")
            val color by animateColorAsState(if (selected) Navy else DotInactive, label = "color")
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(8.dp)
                    .width(width)
                    .background(color, CircleShape),
            )
        }
    }
}
