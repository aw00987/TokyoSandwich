package com.github.aw00987.tokyosandwich.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.core.graphics.createBitmap
import com.github.aw00987.tokyosandwich.R

private const val SIZE_DP = 26
private const val SHADOW_DP = 2f

/** A weather picture in its dark theme colours, which are the light ones, with the shadow the widget's text has. */
internal fun widgetIcon(context: Context, @DrawableRes icon: Int): Bitmap {
    val night = Configuration(context.resources.configuration).apply {
        uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or Configuration.UI_MODE_NIGHT_YES
    }
    val density = context.resources.displayMetrics.density
    val size = (SIZE_DP * density).toInt()
    val inset = (SHADOW_DP * density).toInt()

    val picture = createBitmap(size, size)
    context.createConfigurationContext(night).getDrawable(icon)!!.run {
        setBounds(inset, inset, size - inset, size - inset)
        draw(Canvas(picture))
    }

    val result = createBitmap(size, size)
    val blur = Paint().apply { maskFilter = BlurMaskFilter(SHADOW_DP * density, BlurMaskFilter.Blur.NORMAL) }
    val shadow = Paint().apply { color = context.getColor(R.color.widget_shadow) }
    Canvas(result).run {
        val offset = IntArray(2)
        val outline = picture.extractAlpha(blur, offset)
        drawBitmap(outline, offset[0].toFloat(), offset[1] + 1f, shadow)
        drawBitmap(picture, 0f, 0f, null)
    }
    return result
}
