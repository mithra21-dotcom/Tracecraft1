package com.tracecraft.app.feature.onboarding.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.tracecraft.app.core.ui.components.TracecraftBrandMark
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
)

private val onboardingPages = listOf(
    OnboardingPage(
        title = "Lost Items",
        description = "Create a lost-item post with its description and last-seen details. Give your community the information they need to help.",
        icon = Icons.Filled.Search,
        accent = Color(0xFF2457D6),
    ),
    OnboardingPage(
        title = "Found Items",
        description = "Share what you found, where you found it, and identifying details that can help it get back to its owner.",
        icon = Icons.Filled.CheckCircle,
        accent = Color(0xFF18815B),
    ),
    OnboardingPage(
        title = "Missing Pets",
        description = "Post a missing-pet alert with a photo, helpful details, and the last-seen location.",
        icon = Icons.Filled.Favorite,
        accent = Color(0xFFD34F75),
    ),
)

@Composable
fun OnboardingScreen(
    onSkip: () -> Unit,
    onGetStarted: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val coroutineScope = rememberCoroutineScope()
    val lastPage = onboardingPages.lastIndex

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val compact = maxHeight < 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = if (compact) 16.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TracecraftBrandMark()
                Text(
                    text = "TRACECRAFT",
                    modifier = Modifier.padding(start = 12.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.2.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (pagerState.currentPage < lastPage) {
                    TextButton(onClick = onSkip) {
                        Text("Skip")
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                OnboardingPageContent(
                    page = onboardingPages[pageIndex],
                    compact = compact,
                )
            }

            PageIndicator(
                currentPage = pagerState.currentPage,
                pageCount = onboardingPages.size,
            )
            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    if (pagerState.currentPage == lastPage) {
                        onGetStarted()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = if (pagerState.currentPage == lastPage) "Get Started" else "Next",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    compact: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        OnboardingArtwork(
            page = page,
            compact = compact,
        )
        Spacer(modifier = Modifier.height(if (compact) 16.dp else 28.dp))
        Text(
            text = page.title,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = page.description,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun OnboardingArtwork(
    page: OnboardingPage,
    compact: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 190.dp else 250.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 176.dp else 220.dp)
                .background(page.accent.copy(alpha = 0.09f), CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = 84.dp, y = 16.dp)
                .size(50.dp)
                .background(Color.White, CircleShape),
        )
        Surface(
            modifier = Modifier.size(if (compact) 128.dp else 154.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.White,
            shadowElevation = 12.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 88.dp else 106.dp)
                        .background(page.accent.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = page.icon,
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 48.dp else 58.dp),
                        tint = page.accent,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = 76.dp, y = (-12).dp)
                .size(38.dp)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(page.accent, CircleShape),
            )
        }
    }
}

@Composable
private fun PageIndicator(
    currentPage: Int,
    pageCount: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val color by animateColorAsState(
                targetValue = if (index == currentPage) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(250),
                label = "page-indicator-color",
            )
            Box(
                modifier = Modifier
                    .size(width = if (index == currentPage) 24.dp else 8.dp, height = 8.dp)
                    .background(color, CircleShape),
            )
        }
    }
}
