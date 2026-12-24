package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CarrieBehavior
import com.example.data.DayPhase
import com.example.data.GraphicsQuality
import com.example.data.InteractableType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * OpenGL ES 2.0 3D renderer for Silencio Escolar.
 * Renders the furnished primary school, articulated Carrie monster, classmates,
 * animated stall doors, day/night atmosphere, flashlight cone, and real-time CCTV camera feeds.
 */
class SchoolGlRenderer(
    private val world: GameWorldState
) : GLSurfaceView.Renderer {

    @Volatile var fpsCap: Int = 60
    @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile var activeSimulation: Boolean = false

    private var program = 0
    private var aPosition = 0
    private var aNormal = 0
    private var aTexCoord = 0
    private var uMVPMatrix = 0
    private var uModelMatrix = 0
    private var uTexture = 0
    private var uColorTint = 0
    private var uAmbientColor = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uCameraPos = 0
    private var uFlashDir = 0
    private var uFlashOn = 0
    private var uEmissive = 0
    private var uLightPos = 0
    private var uLightColor = 0
    private var uLightStrength = 0
    private var uCctvMode = 0
    private var uTime = 0

    private lateinit var cube: UnitCubeMesh
    private var textures = IntArray(0)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var animTime = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        program = GlShaders.compileProgram(GlShaders.VERTEX_SHADER, GlShaders.FRAGMENT_SHADER)
        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        uMVPMatrix = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uTexture = GLES20.glGetUniformLocation(program, "uTexture")
        uColorTint = GLES20.glGetUniformLocation(program, "uColorTint")
        uAmbientColor = GLES20.glGetUniformLocation(program, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
        uFlashDir = GLES20.glGetUniformLocation(program, "uFlashDir")
        uFlashOn = GLES20.glGetUniformLocation(program, "uFlashOn")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uLightPos = GLES20.glGetUniformLocation(program, "uLightPos")
        uLightColor = GLES20.glGetUniformLocation(program, "uLightColor")
        uLightStrength = GLES20.glGetUniformLocation(program, "uLightStrength")
        uCctvMode = GLES20.glGetUniformLocation(program, "uCctvMode")
        uTime = GLES20.glGetUniformLocation(program, "uTime")

        cube = UnitCubeMesh()
        textures = ProceduralTextures.createAllGlTextures()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val h = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, width, h)
        val aspect = width.toFloat() / h.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.15f, 65f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val targetFrameMs = (1000L / fpsCap.coerceIn(24, 60))
        val nowNs = System.nanoTime()
        val elapsedMs = (nowNs - lastFrameNs) / 1_000_000L
        if (elapsedMs < targetFrameMs - 2) {
            runCatching { Thread.sleep((targetFrameMs - elapsedMs - 1).coerceAtLeast(1)) }
        }
        val frameNs = System.nanoTime()
        val dt = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameNs
        animTime += dt

        if (activeSimulation) {
            world.step(dt)
        }

        // Dynamic sky, ambient, and fog matching time of day (Day -> Afternoon -> Dusk -> Night)
        val phase = world.currentDayPhase()
        val (skyR, skyG, skyB, ambR, ambG, ambB) = when (phase) {
            DayPhase.DAY -> FloatArray(6) {
                when (it) {
                    0 -> 0.42f; 1 -> 0.56f; 2 -> 0.68f
                    3 -> 0.58f; 4 -> 0.62f; else -> 0.66f
                }
            }.let { Sex(it[0], it[1], it[2], it[3], it[4], it[5]) }
            DayPhase.AFTERNOON -> Sex(0.32f, 0.28f, 0.28f, 0.46f, 0.40f, 0.36f)
            DayPhase.DUSK -> Sex(0.16f, 0.11f, 0.18f, 0.30f, 0.24f, 0.30f)
            DayPhase.NIGHT -> Sex(0.03f, 0.04f, 0.07f, 0.16f, 0.18f, 0.25f)
        }

        val fogR = if (world.cctvActive) 0.02f else skyR * 0.55f
        val fogG = if (world.cctvActive) 0.06f else skyG * 0.55f
        val fogB = if (world.cctvActive) 0.03f else skyB * 0.55f

        GLES20.glClearColor(skyR * 0.72f, skyG * 0.72f, skyB * 0.72f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Camera setup: either Luisa first-person OR live Security CCTV camera feed
        val camX: Float
        val camY: Float
        val camZ: Float
        val yawDeg: Float
        val pitchDeg: Float
        if (world.cctvActive) {
            val cam = SchoolMap.cctvCameras[world.activeCameraIndex.coerceIn(0, SchoolMap.cctvCameras.lastIndex)]
            camX = cam.x
            camY = cam.y
            camZ = cam.z
            yawDeg = cam.yawDeg + sin(animTime * 0.35f) * 14f // subtle CCTV pan
            pitchDeg = cam.pitchDeg
        } else {
            camX = world.playerX
            val baseHeight = if (world.isCrouching) 0.92f else 1.56f
            camY = baseHeight + sin(world.headBobPhase) * (if (world.isSprinting) 0.07f else 0.035f)
            camZ = world.playerZ
            yawDeg = world.playerYaw
            pitchDeg = world.playerPitch
        }

        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())
        val dirX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val dirY = sin(pitchRad).toFloat()
        val dirZ = (-cos(yawRad) * cos(pitchRad)).toFloat()

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + dirX, camY + dirY, camZ + dirZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)

        cube.vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, cube.strideBytes, cube.vertexBuffer)

        cube.vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, cube.strideBytes, cube.vertexBuffer)

        cube.vertexBuffer.position(6)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, cube.strideBytes, cube.vertexBuffer)

        GLES20.glUniform3f(uAmbientColor, ambR, ambG, ambB)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogDensity, graphicsQuality.fogDensity * (if (phase == DayPhase.NIGHT) 1.25f else 0.85f))
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(uFlashDir, dirX, dirY, dirZ)
        GLES20.glUniform1f(uFlashOn, if (world.flashlightOn && !world.cctvActive) 1f else 0f)
        GLES20.glUniform1f(uCctvMode, if (world.cctvActive) 1f else 0f)
        GLES20.glUniform1f(uTime, animTime)

        // Pick nearest flickering overhead fluorescent light to camera
        var nearLight = SchoolMap.lights.first()
        var bestLDist = Float.MAX_VALUE
        for (lf in SchoolMap.lights) {
            val d = hypot(lf.x - camX, lf.z - camZ)
            if (d < bestLDist) {
                bestLDist = d
                nearLight = lf
            }
        }
        val flicker = if (world.lightsFlickerOut) {
            0.12f
        } else {
            val wave = sin(animTime * 9.5f + nearLight.flickerSeed) * sin(animTime * 23f + nearLight.flickerSeed)
            if (wave > 0.72f) 0.42f else 1.25f
        }
        GLES20.glUniform3f(uLightPos, nearLight.x, nearLight.y, nearLight.z)
        GLES20.glUniform3f(uLightColor, nearLight.r, nearLight.g, nearLight.b)
        GLES20.glUniform1f(uLightStrength, flicker)

        // 1. Floors & Ceilings (grouped by area for crisp materials)
        drawBox(SchoolMap.WORLD_W * 0.5f, -0.1f, SchoolMap.WORLD_D * 0.5f, SchoolMap.WORLD_W, 0.2f, SchoolMap.WORLD_D, SchoolMap.TEX_TERRAZZO, 0.88f, 0.90f, 0.92f)
        // Bathroom ceramic floor overlay
        drawBox(6.0f, 0.006f, 6.0f, 8.0f, 0.01f, 8.0f, SchoolMap.TEX_TILE_BATH, 0.92f, 0.96f, 0.94f)
        // Courtyard grass floor overlay
        drawBox(24.0f, 0.01f, 21.0f, 20.0f, 0.015f, 8.0f, SchoolMap.TEX_GRASS, 0.95f, 0.95f, 0.95f)

        // Roof ceiling leaving courtyard open to sky!
        drawBox(24.0f, SchoolMap.WALL_H + 0.1f, 8.5f, SchoolMap.WORLD_W, 0.2f, 17.0f, SchoolMap.TEX_CEILING, 0.86f, 0.88f, 0.86f)
        drawBox(24.0f, SchoolMap.WALL_H + 0.1f, 30.5f, SchoolMap.WORLD_W, 0.2f, 11.0f, SchoolMap.TEX_CEILING, 0.86f, 0.88f, 0.86f)
        drawBox(7.0f, SchoolMap.WALL_H + 0.1f, 21.0f, 14.0f, 0.2f, 8.0f, SchoolMap.TEX_CEILING, 0.86f, 0.88f, 0.86f)
        drawBox(41.0f, SchoolMap.WALL_H + 0.1f, 21.0f, 14.0f, 0.2f, 8.0f, SchoolMap.TEX_CEILING, 0.86f, 0.88f, 0.86f)

        // 2. Walls (bathroom gets tile walls, rest get plaster wainscoting)
        for (w in SchoolMap.walls) {
            val cx = (w.minX + w.maxX) * 0.5f
            val cz = (w.minZ + w.maxZ) * 0.5f
            val isBath = cx < 11.5f && cz < 11.5f
            val tex = if (isBath) SchoolMap.TEX_WALL_BATH else SchoolMap.TEX_WALL_PLASTER
            drawBox(cx, w.height * 0.5f, cz, w.maxX - w.minX, w.height, w.maxZ - w.minZ, tex, 1f, 1f, 1f)
        }

        // 3. Fluorescent ceiling strips (emissive!)
        for (lf in SchoolMap.lights) {
            val stripOn = if (world.lightsFlickerOut) 0.1f else if (lf == nearLight) flicker * 0.85f else 0.9f
            drawBox(lf.x, lf.y + 0.08f, lf.z, 1.35f, 0.09f, 0.28f, SchoolMap.TEX_KEY_GLOW, lf.r * stripOn, lf.g * stripOn, lf.b * stripOn, emissive = 1f)
        }

        // 4. Furnished school props
        for (b in SchoolMap.props) {
            if (b.tex == SchoolMap.TEX_KEY_GLOW && b.x > 40f && b.z < 6f) {
                if (world.hasMasterKey) continue
                val bob = sin(animTime * 3.8f) * 0.06f
                drawBox(b.x, b.y + bob, b.z, b.w, b.h, b.d, b.tex, b.r, b.g, b.b, emissive = 0.95f)
            } else {
                val em = if (b.tex == SchoolMap.TEX_KEY_GLOW) 0.9f else 0f
                drawBox(b.x, b.y, b.z, b.w, b.h, b.d, b.tex, b.r, b.g, b.b, emissive = em)
            }
        }

        // 5. Interactive Bathroom Stall Doors (hinged swing animation!)
        for (it in world.interactables) {
            if (it.type == InteractableType.STALL_DOOR) {
                val rotDeg = if (it.isOpen) -78f else 0f
                drawRotatedBox(it.x, 1.0f, it.z, 1.75f, 1.95f, 0.10f, rotDeg, SchoolMap.TEX_DOOR, 0.56f, 0.68f, 0.66f)
            }
        }

        // 6. Classmate NPCs (Mateo in Library, Sofía near Salón 2°B)
        for (buddy in SchoolMap.npcBuddies) {
            drawClassmate(buddy)
        }

        // 7. Articulated 3D Carrie Monster (dark school uniform, floating red ribbon, glowing eyes, elongated swaying arms)
        drawCarrie()

        GLES20.glDisableVertexAttribArray(aPosition)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aTexCoord)
    }

    private fun drawClassmate(b: NpcBuddy) {
        val breathe = sin(animTime * 2.2f + b.x) * 0.025f
        // Legs
        drawRotatedBox(b.x - 0.12f, 0.34f, b.z, 0.18f, 0.68f, 0.18f, b.yawDeg, SchoolMap.TEX_LOCKER, 0.18f, 0.22f, 0.30f)
        drawRotatedBox(b.x + 0.12f, 0.34f, b.z, 0.18f, 0.68f, 0.18f, b.yawDeg, SchoolMap.TEX_LOCKER, 0.18f, 0.22f, 0.30f)
        // Torso uniform
        drawRotatedBox(b.x, 0.96f + breathe, b.z, 0.44f, 0.58f, 0.26f, b.yawDeg, SchoolMap.TEX_WALL_PLASTER, b.shirtR, b.shirtG, b.shirtB)
        // Head
        drawRotatedBox(b.x, 1.44f + breathe, b.z, 0.30f, 0.32f, 0.30f, b.yawDeg, SchoolMap.TEX_TILE_BATH, 0.88f, 0.72f, 0.60f)
        // Backpack
        drawRotatedBox(b.x, 0.98f + breathe, b.z + 0.18f, 0.34f, 0.40f, 0.16f, b.yawDeg, SchoolMap.TEX_WOOD, 0.74f, 0.34f, 0.24f)
    }

    private fun drawCarrie() {
        val cx = world.carrieX
        val cz = world.carrieZ
        val yaw = world.carrieYaw
        val p = world.carrieAnimPhase
        val sway = sin(p) * 0.08f
        val headTilt = if (world.carrieBehavior == CarrieBehavior.MIMIC_LURE) 22f else sin(animTime * 2.1f) * 14f
        val rad = Math.toRadians(yaw.toDouble())
        val fwdX = sin(rad).toFloat()
        val fwdZ = -cos(rad).toFloat()
        val rightX = cos(rad).toFloat()
        val rightZ = sin(rad).toFloat()

        // Tall eerie slender shadow legs
        drawRotatedBox(cx - rightX * 0.14f, 0.48f, cz - rightZ * 0.14f, 0.14f, 0.96f, 0.14f, yaw, SchoolMap.TEX_LOCKER, 0.08f, 0.09f, 0.12f)
        drawRotatedBox(cx + rightX * 0.14f, 0.48f, cz + rightZ * 0.14f, 0.14f, 0.96f, 0.14f, yaw, SchoolMap.TEX_LOCKER, 0.08f, 0.09f, 0.12f)

        // Tattered dark school pleated skirt / torso silhouette
        drawRotatedBox(cx, 1.18f + sway * 0.5f, cz, 0.52f, 0.64f, 0.36f, yaw, SchoolMap.TEX_LOCKER, 0.10f, 0.11f, 0.15f)
        drawRotatedBox(cx, 1.68f + sway, cz, 0.42f, 0.56f, 0.28f, yaw, SchoolMap.TEX_LOCKER, 0.09f, 0.10f, 0.14f)

        // Elongated swaying monster arms
        val armSwing = sin(p) * 0.18f
        drawRotatedBox(cx - rightX * 0.32f + fwdX * armSwing, 1.25f + sway, cz - rightZ * 0.32f + fwdZ * armSwing, 0.11f, 1.05f, 0.11f, yaw, SchoolMap.TEX_LOCKER, 0.08f, 0.08f, 0.10f)
        drawRotatedBox(cx + rightX * 0.32f - fwdX * armSwing, 1.25f + sway, cz + rightZ * 0.32f - fwdZ * armSwing, 0.11f, 1.05f, 0.11f, yaw, SchoolMap.TEX_LOCKER, 0.08f, 0.08f, 0.10f)

        // Head
        drawRotatedBox(cx, 2.18f + sway, cz, 0.32f, 0.36f, 0.32f, yaw + headTilt, SchoolMap.TEX_LOCKER, 0.06f, 0.06f, 0.08f)

        // Floating crimson hair ribbon (signature Carrie visual!)
        val ribWave = sin(animTime * 4.5f) * 0.18f
        drawRotatedBox(cx - fwdX * 0.24f + rightX * ribWave, 2.02f + sway, cz - fwdZ * 0.24f + rightZ * ribWave, 0.55f, 0.09f, 0.06f, yaw + 18f, SchoolMap.TEX_KEY_GLOW, 0.78f, 0.18f, 0.24f, emissive = 0.45f)

        // Glowing haunting pale-amber / crimson eyes!
        val hunting = world.carrieBehavior == CarrieBehavior.HUNT
        val eR = if (hunting) 1.0f else 0.96f
        val eG = if (hunting) 0.24f else 0.76f
        val eB = if (hunting) 0.24f else 0.32f
        val ex = cx + fwdX * 0.17f
        val ez = cz + fwdZ * 0.17f
        drawBox(ex - rightX * 0.075f, 2.20f + sway, ez - rightZ * 0.075f, 0.06f, 0.045f, 0.04f, SchoolMap.TEX_KEY_GLOW, eR, eG, eB, emissive = 1f)
        drawBox(ex + rightX * 0.075f, 2.20f + sway, ez + rightZ * 0.075f, 0.06f, 0.045f, 0.04f, SchoolMap.TEX_KEY_GLOW, eR, eG, eB, emissive = 1f)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        texIdx: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        drawRotatedBox(x, y, z, w, h, d, 0f, texIdx, r, g, b, emissive)
    }

    private fun drawRotatedBox(
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        rotYDeg: Float,
        texIdx: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, -rotYDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, w, h, d)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[texIdx.coerceIn(0, textures.lastIndex)])
        GLES20.glUniform1i(uTexture, 0)
        GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMVPMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uColorTint, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)

        cube.indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, cube.indexCount, GLES20.GL_UNSIGNED_SHORT, cube.indexBuffer)
    }

    private data class Sex(
        val sr: Float, val sg: Float, val sb: Float,
        val ar: Float, val ag: Float, val ab: Float
    )
}
