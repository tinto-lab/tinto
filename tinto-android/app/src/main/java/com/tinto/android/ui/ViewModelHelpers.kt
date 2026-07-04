package com.tinto.android.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

@PublishedApi
internal fun Context.findActivity(): ComponentActivity {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    error("No ComponentActivity found")
}

/**
 * A ViewModel scoped to the Activity, optionally keyed. Ports the iOS
 * `CafeVMStore` pattern: `activityViewModel(key = "loyalty-$cafeId") { ... }`
 * returns the same instance every time that cafe is visited, so back-navigation
 * reuses existing VMs instead of re-fetching.
 */
@Composable
inline fun <reified VM : ViewModel> activityViewModel(
    key: String? = null,
    noinline factory: (() -> VM)? = null,
): VM {
    val activity = LocalContext.current.findActivity()
    return if (factory == null) {
        viewModel(viewModelStoreOwner = activity, key = key)
    } else {
        viewModel(
            viewModelStoreOwner = activity,
            key = key,
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = factory() as T
            },
        )
    }
}
