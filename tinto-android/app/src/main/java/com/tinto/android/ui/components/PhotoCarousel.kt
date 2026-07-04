package com.tinto.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.CafePhoto
import com.tinto.android.model.ReportableType
import com.tinto.android.ui.screens.ReportContentSheet
import com.tinto.android.ui.theme.Claude

/** Port of the iOS `PhotoCarouselView`: swipeable photos with a report flag. */
@Composable
fun PhotoCarousel(photos: List<CafePhoto>, onReported: () -> Unit = {}) {
    if (photos.isEmpty()) return

    val token by AuthTokenStore.tokenFlow.collectAsState()
    var reportingPhoto by remember { mutableStateOf<CafePhoto?>(null) }
    val pagerState = rememberPagerState(pageCount = { photos.size })

    Box(
        Modifier
            .fillMaxWidth()
            .height(240.dp),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val photo = photos[page]
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Claude.sand),
            ) {
                AsyncImage(
                    model = photo.url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (token != null) {
                    IconButton(
                        onClick = { reportingPhoto = photo },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Claude.ink.copy(alpha = 0.55f)),
                    ) {
                        Icon(
                            Icons.Outlined.Flag,
                            contentDescription = "Report photo",
                            tint = Claude.background,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Page indicator dots
        if (photos.size > 1) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(photos.size) { index ->
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (pagerState.currentPage == index) Claude.background
                                else Claude.background.copy(alpha = 0.5f)
                            ),
                    )
                }
            }
        }
    }

    reportingPhoto?.let { photo ->
        ReportContentSheet(
            contentType = ReportableType.PHOTO,
            contentId = photo.id,
            onReported = onReported,
            onDismiss = { reportingPhoto = null },
        )
    }
}
