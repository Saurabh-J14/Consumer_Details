package com.example.feeder.utils

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.feeder.R

/**
 * targetSdk 35+ forces edge-to-edge, so a fragment's top views are drawn under the status bar,
 * and the status bar swallows taps on them. This adds the status bar (and display cutout)
 * height to the view's top padding, so its content sits below the status bar while its
 * background still fills the area behind it. The view's original top padding is kept, and
 * calling this again on the same view (e.g. a retained binding) does not stack the inset.
 */
fun View.applyStatusBarPadding() {
    val initialTop = (getTag(R.id.tag_initial_padding_top) as? Int)
        ?: paddingTop.also { setTag(R.id.tag_initial_padding_top, it) }
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val topInset = insets.getInsets(
            WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
        ).top
        v.updatePadding(top = initialTop + topInset)
        insets
    }
    ViewCompat.requestApplyInsets(this)
}
