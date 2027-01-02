package com.calendarmods

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import androidx.core.graphics.withTranslation

/** The print uses progressively narrower numerals for the teens and the twenties. */
internal object DateFigures {
    private val contours = listOf(
        "M230 0C66 0 0 96 0 290S66 580 230 580 460 481 460 290 394 0 230 0Z " +
            "M230 128C178 128 165 202 165 290S178 448 230 448 295 376 295 290 282 128 230 128Z",
        "M0 123Q232 123 266 0H460V580H190V247H0Z",
        "M9 235C9 86 92 0 235 0 363 0 460 62 460 183 460 299 355 345 232 427" +
            "H460V580H0C0 466 37 409 156 329 254 263 291 226 291 185 " +
            "Q291 132 234 132C178 132 169 180 158 235Z",
        "M14 189C22 57 92 0 232 0 373 0 445 56 445 159Q445 226 393 263 " +
            "Q460 304 460 393C460 509 370 580 232 580 74 580 0 499 0 363H162 " +
            "Q165 447 230 447Q289 447 289 387Q289 332 221 332H194V221H219 " +
            "Q285 221 285 176Q285 130 231 130Q183 130 166 189Z",
        "M245 0H398V318H460V460H398V580H236V460H0V318Z M236 179L137 318H236Z",
        "M65 0H407V143H195L181 198Q215 183 265 183C391 183 460 254 460 380 " +
            "C460 504 366 580 229 580Q35 580 0 409L163 390Q183 441 232 441 " +
            "Q292 441 292 368Q292 295 232 295Q192 295 173 327H14Z",
        "M460 158L304 166Q289 119 245 119Q186 119 180 217Q225 193 283 193 " +
            "C390 193 460 277 460 382 460 500 372 580 236 580 78 580 0 480 0 295 " +
            "C0 100 88 0 250 0Q421 0 460 158Z M232 310C154 310 154 450 232 450S310 310 232 310Z",
        "M0 0H460V134C337 248 282 387 278 580H90Q99 365 271 149H0Z",
        "M230 0C100 0 16 63 16 157Q16 226 72 267Q0 315 0 405C0 518 97 580 230 580 " +
            "S460 518 460 405Q460 315 388 267Q444 226 444 157C444 63 360 0 230 0Z " +
            "M230 122C158 122 158 225 230 225S302 122 230 122Z " +
            "M230 325C148 325 148 452 230 452S312 325 230 325Z",
        "M12 430L169 410Q182 457 228 457Q286 457 290 350Q244 385 181 385 " +
            "C71 385 0 296 0 189 0 72 89 0 225 0 384 0 460 102 460 288 " +
            "C460 483 370 580 216 580Q49 580 12 430Z M226 127C149 127 149 263 226 263S303 127 226 127Z",
    )

    // Subtract two nested strokes once, so the white keyline remains crisp at any zoom.
    private val figures = contours.map { svg ->
        val outer = PathParser.createPathFromPathData(svg).apply { fillType = Path.FillType.EVEN_ODD }
        fun inset(amount: Float): Path {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.MITER
                strokeWidth = 2 * amount
            }
            val edge = Path()
            stroke.getFillPath(outer, edge)
            return Path(outer).apply { op(edge, Path.Op.DIFFERENCE) }
        }
        val line = inset(15.3f).apply { op(inset(19.5f), Path.Op.DIFFERENCE) }
        Path(outer).apply { op(line, Path.Op.DIFFERENCE) }
    }

    /** All positions use the rectified master, 1050 units across. */
    fun draw(canvas: Canvas, paint: Paint, number: Int, x: Float, y: Float, width: Float, height: Float) {
        fun glyph(n: Int, left: Float, w: Float) {
            canvas.withTranslation(x + width * left, y) {
                scale(width * w / 460, height / 580)
                drawPath(figures[n], paint)
            }
        }
        when {
            number < 10 -> glyph(number, 0f, 1f)
            number == 11 -> {
                glyph(1, 0f, .428f)
                glyph(1, .572f, .428f)
            }
            number < 20 -> {
                glyph(1, 0f, .379f)
                glyph(number % 10, .43f, .57f)
            }
            number % 10 == 1 -> {
                glyph(number / 10, 0f, .544f)
                glyph(1, .65f, .35f)
            }
            else -> {
                glyph(number / 10, 0f, .494f)
                glyph(number % 10, .506f, .494f)
            }
        }
    }

    fun largeWidth(day: Int) = when (day) {
        1 -> 291f
        7 -> 425f
        in 2..9 -> 455f
        11 -> 622f
        in 10..19 -> 702f
        21, 31 -> 656f
        else -> 718f
    }
}
