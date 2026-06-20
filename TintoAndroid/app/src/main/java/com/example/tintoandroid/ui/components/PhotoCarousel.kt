package com.example.tintoandroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.tintoandroid.data.model.VendorPhoto
import com.example.tintoandroid.ui.theme.TintoTheme

@Composable
fun PhotoCarousel(
    photos: List<VendorPhoto>,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { photos.size })

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val photo = photos[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TintoTheme.claudeSand),
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = photo.url,
                    contentDescription = "Cafe Image",
                    contentScale = ContentScale.Crop,
                    loading = {
                        CircularProgressIndicator(
                            color = TintoTheme.claudeCrail,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
