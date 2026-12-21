package com.example.myapplication

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

class GameView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private enum class Screen { MENU, PLAYING, PAUSED, OVER }
    private enum class Bonus { FAST, TRIPLE, SHIELD }

    private class Enemy(val startX: Float, val pink: Boolean) {
        var x = startX
        var y = 30f
    }

    private class Shot(var x: Float, var y: Float, val speedX: Float)
    private class Drop(val x: Float, var y: Float, val bonus: Bonus)
    private class Blast(val x: Float, val y: Float, var time: Float = 0.3f)

    private val enemies = mutableListOf<Enemy>()
    private val shots = mutableListOf<Shot>()
    private val drops = mutableListOf<Drop>()
    private val blasts = mutableListOf<Blast>()
    private val settings = context.getSharedPreferences("patrol", Context.MODE_PRIVATE)
    private var best = settings.getInt("best", 0)

    private var screen = Screen.MENU
    private var score = 0
    private var lives = 3
    private var planeX = 180f
    private var targetX = 180f
    private var fast = 0f
    private var triple = 0f
    private var shield = false
    private var protectedTime = 0f
    private var nextShot = 0f
    private var nextEnemy = 0f
    private var spawned = 0
    private var bonusIndex = 0
    private var lastFrame = 0L
    private var time = 0f

    // Игровое поле шириной 360 единиц на любом экране.
    private val gameScale get() = width / 360f
    private val fieldHeight get() = height / gameScale
    private val planeY get() = fieldHeight - 92f
    private val buttonY get() = fieldHeight * 0.69f

    private fun startGame() {
        enemies.clear()
        shots.clear()
        drops.clear()
        blasts.clear()
        score = 0
        lives = 3
        planeX = 180f
        targetX = planeX
        fast = 0f
        triple = 0f
        shield = false
        protectedTime = 0f
        nextShot = 0f
        nextEnemy = 0f
        spawned = 0
        bonusIndex = 0
        screen = Screen.PLAYING
    }

    private fun update(dt: Float) {
        planeX += (targetX - planeX).coerceIn(-650f * dt, 650f * dt)
        fast -= dt
        triple -= dt
        protectedTime -= dt
        nextShot -= dt
        nextEnemy -= dt
        blasts.removeAll {
            it.time -= dt
            it.time <= 0f
        }

        if (nextShot <= 0f) {
            shots.add(Shot(planeX, planeY - 26f, 0f))
            if (triple > 0f) {
                shots.add(Shot(planeX - 10f, planeY - 18f, -115f))
                shots.add(Shot(planeX + 10f, planeY - 18f, 115f))
            }
            nextShot = if (fast > 0f) 0.12f else 0.29f
        }
        for (shot in shots) {
            shot.x += shot.speedX * dt
            shot.y -= 530f * dt
        }
        shots.removeAll { it.y < 48f || it.x !in -10f..370f }

        if (nextEnemy <= 0f) {
            val x = if (spawned == 0) 180f else Random.nextInt(50, 311).toFloat()
            enemies.add(Enemy(x, spawned % 3 == 2))
            spawned++
            nextEnemy = (1.45f - spawned * 0.024f).coerceAtLeast(0.58f)
        }

        for (i in enemies.indices.reversed()) {
            val enemy = enemies[i]
            val speed = 85f + (spawned * 2f).coerceAtMost(95f)
            enemy.y += speed * dt * if (enemy.pink) 1.18f else 1f
            enemy.x = enemy.startX + sin(enemy.y / 50f) * if (enemy.pink) 24f else 9f

            val hit = shots.firstOrNull {
                enemy.y >= 76f && abs(it.x - enemy.x) < 23f && abs(it.y - enemy.y) < 23f
            }
            if (hit != null) {
                shots.remove(hit)
                enemies.removeAt(i)
                blasts.add(Blast(enemy.x, enemy.y))
                score += 10
                if (score > best) {
                    best = score
                    settings.edit().putInt("best", best).apply()
                }
                // Бонус выпадает с первого и каждого третьего следующего врага.
                if ((score / 10 - 1) % 3 == 0) {
                    drops.add(Drop(enemy.x, enemy.y, Bonus.values()[bonusIndex]))
                    bonusIndex = (bonusIndex + 1) % 3
                }
            } else if (enemy.y > planeY + 34f ||
                (abs(enemy.x - planeX) < 38f && abs(enemy.y - planeY) < 33f)) {
                enemies.removeAt(i)
                if (protectedTime <= 0f) {
                    if (shield) shield = false else lives--
                    protectedTime = 1f
                    blasts.add(Blast(enemy.x, enemy.y))
                    if (lives == 0) {
                        screen = Screen.OVER
                        return
                    }
                }
            }
        }

        for (i in drops.indices.reversed()) {
            val drop = drops[i]
            drop.y += 155f * dt
            if (abs(drop.x - planeX) < 40f && abs(drop.y - planeY) < 38f) {
                when (drop.bonus) {
                    Bonus.FAST -> fast = 8f
                    Bonus.TRIPLE -> triple = 8f
                    Bonus.SHIELD -> shield = true
                }
                drops.removeAt(i)
            } else if (drop.y > planeY + 40f) {
                drops.removeAt(i)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x / gameScale
        val y = event.y / gameScale
        if (event.action == MotionEvent.ACTION_DOWN) {
            if (screen != Screen.PLAYING) {
                if (abs(x - 180f) < 118f && abs(y - buttonY) < 34f) {
                    if (screen == Screen.PAUSED) screen = Screen.PLAYING else startGame()
                    lastFrame = 0L
                    invalidate()
                }
                return true
            }
            if (x > 302f && y < 62f) {
                screen = Screen.PAUSED
                invalidate()
                return true
            }
        }
        if (screen == Screen.PLAYING && (event.action == MotionEvent.ACTION_DOWN ||
                    event.action == MotionEvent.ACTION_MOVE)) {
            targetX = x.coerceIn(27f, 333f)
        }
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus && screen == Screen.PLAYING) screen = Screen.PAUSED
        lastFrame = 0L
        invalidate()
    }

    private val sky = BitmapFactory.decodeResource(resources, R.drawable.galaxy)
    private val controls = BitmapFactory.decodeResource(resources, R.drawable.controls)
    private val sprites = BitmapFactory.decodeResource(resources, R.drawable.sprites)

    // Области с отдельными картинками на двух листах.
    private val logo = Rect(0, 0, 1254, 516)
    private val button = Rect(20, 555, 1230, 825)
    private val pause = Rect(10, 875, 360, 1230)
    private val cup = Rect(400, 875, 815, 1234)
    private val bubble = Rect(845, 860, 1254, 1254)
    private val plane = Rect(39, 26, 393, 416)
    private val saucer = Rect(430, 42, 821, 390)
    private val squid = Rect(874, 50, 1218, 387)
    private val icons = arrayOf(
        Rect(37, 448, 394, 811),
        Rect(448, 448, 803, 811),
        Rect(860, 448, 1220, 811)
    )
    private val names = arrayOf("Быстрый огонь", "Тройной залп", "Щит")
    private val bullet = Rect(155, 870, 278, 1232)
    private val explosion = Rect(435, 864, 812, 1227)
    private val heart = Rect(867, 902, 1219, 1206)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    private val area = RectF()

    private fun Canvas.picture(image: Rect, x: Float, y: Float, w: Float, h: Float = w * image.height() / image.width()) {
        val sheet = when (image) {
            logo, button, pause, cup, bubble -> controls
            else -> sprites
        }
        area.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2)
        drawBitmap(sheet, image, area, paint)
    }

    private fun Canvas.label(text: String, x: Float, y: Float, size: Float, dark: Boolean = false) {
        paint.textSize = size
        paint.color = if (dark) 0xFF35194D.toInt() else Color.WHITE
        if (!dark) paint.setShadowLayer(4f, 0f, 2f, 0xFF151038.toInt())
        drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
        paint.clearShadowLayer()
    }

    private fun drawMenu(canvas: Canvas) = with(canvas) {
        val h = fieldHeight
        val bob = sin(time * 2.5f) * 5f
        picture(cup, 126f, h * 0.057f, 25f)
        label("РЕКОРД  $best", 198f, h * 0.057f, 16f)
        picture(logo, 180f, h * 0.2f, 326f)

        if (screen == Screen.MENU) {
            picture(squid, 79f, h * 0.38f + bob, 53f)
            picture(saucer, 180f, h * 0.36f - bob, 81f)
            picture(squid, 281f, h * 0.38f + bob, 53f)
            picture(plane, 180f, h * 0.528f + bob, 111f)
        } else {
            label(if (screen == Screen.OVER) "ИГРА ОКОНЧЕНА" else "ПАУЗА", 180f, h * 0.38f, 28f)
            label("Счёт  $score", 180f, h * 0.44f, 22f)
            picture(plane, 180f, h * 0.55f + bob, 83f)
        }

        val action = when (screen) {
            Screen.PAUSED -> "ПРОДОЛЖИТЬ"
            Screen.OVER -> "ЕЩЁ РАЗ"
            else -> "ИГРАТЬ"
        }
        picture(button, 180f, buttonY, 238f, 65f)
        label(action, 180f, buttonY - 3f, 22f, true)
        label("Веди самолёт пальцем", 180f, h * 0.778f, 17f)
        label("Стрельба автоматическая", 180f, h * 0.81f, 14f)
        for (i in icons.indices) {
            val x = 68f + 112f * i
            picture(icons[i], x, h * 0.89f, 37f)
            label(names[i], x, h * 0.945f, 13f)
        }
    }

    private fun drawGame(canvas: Canvas) = with(canvas) {
        save()
        clipRect(0f, 55f, 360f, fieldHeight)
        for (shot in shots) picture(bullet, shot.x, shot.y, 9f, 24f)
        for (enemy in enemies) {
            picture(if (enemy.pink) squid else saucer, enemy.x, enemy.y, 50f)
        }
        for (blast in blasts) {
            paint.alpha = (blast.time * 850).toInt().coerceIn(0, 255)
            picture(explosion, blast.x, blast.y, 90f - blast.time * 175f)
        }
        paint.alpha = 255
        for (drop in drops) picture(icons[drop.bonus.ordinal], drop.x, drop.y, 35f)
        if (shield) picture(bubble, planeX, planeY, 87f)
        if (protectedTime <= 0f || (protectedTime * 10).toInt() % 2 == 0) {
            picture(plane, planeX, planeY, 58f)
        }

        restore()
        for (i in 0 until lives) picture(heart, 25f + 28f * i, 29f, 25f)
        label(score.toString(), 180f, 29f, 26f)
        picture(pause, 330f, 30f, 39f)
        if (fast > 0) {
            picture(icons[0], 38f, fieldHeight - 26f, 29f)
            label("${ceil(fast).toInt()} с", 74f, fieldHeight - 26f, 16f)
        }
        if (triple > 0) {
            picture(icons[1], 154f, fieldHeight - 26f, 29f)
            label("${ceil(triple).toInt()} с", 190f, fieldHeight - 26f, 16f)
        }
        if (shield) {
            picture(icons[2], 265f, fieldHeight - 26f, 29f)
            label("Щит", 307f, fieldHeight - 26f, 16f)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceAtMost(0.05f)
        lastFrame = now
        time += dt
        if (screen == Screen.PLAYING) update(dt)

        canvas.scale(gameScale, gameScale)
        area.set(0f, 0f, 360f, fieldHeight)
        canvas.drawBitmap(sky, null, area, paint)
        if (screen == Screen.PLAYING) drawGame(canvas) else drawMenu(canvas)
        if (hasWindowFocus() && screen != Screen.PAUSED) postInvalidateOnAnimation()
    }
}
