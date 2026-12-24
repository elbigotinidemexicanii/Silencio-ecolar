package com.example.game

import com.example.data.CctvCameraDef
import com.example.data.InteractableType
import com.example.data.SchoolZone
import com.example.data.StoryNote
import com.example.data.WorldInteractable
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

data class WallRect(
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val height: Float = 3.4f,
    val isWindow: Boolean = false
)

data class PropBox(
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float,
    val h: Float,
    val d: Float,
    val tex: Int,
    val r: Float = 1f,
    val g: Float = 1f,
    val b: Float = 1f,
    val solid: Boolean = false
)

data class LightFixture(
    val x: Float,
    val y: Float,
    val z: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val flickerSeed: Float,
    val zone: SchoolZone
)

data class NpcBuddy(
    val id: String,
    val name: String,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val zone: SchoolZone
)

/**
 * Tile-based 24x18 primary school map (48m x 36m).
 * Each tile is TILE_SIZE = 2.0m.
 * Guarantees unobstructed doorways, realistic room furniture density,
 * BFS navigation for Carrie, CCTV camera rigs, and zone detection.
 */
object SchoolMap {
    const val COLS = 24
    const val ROWS = 18
    const val TILE = 2.0f
    const val WORLD_W = COLS * TILE
    const val WORLD_D = ROWS * TILE
    const val WALL_H = 3.6f

    // Texture IDs matching ProceduralTextures array indices
    const val TEX_TILE_BATH = 0
    const val TEX_TERRAZZO = 1
    const val TEX_WALL_PLASTER = 2
    const val TEX_WALL_BATH = 3
    const val TEX_WOOD = 4
    const val TEX_LOCKER = 5
    const val TEX_CHALKBOARD = 6
    const val TEX_GRASS = 7
    const val TEX_CEILING = 8
    const val TEX_BOOKS = 9
    const val TEX_DOOR = 10
    const val TEX_KEY_GLOW = 11

    // 0 = floor, 1 = solid wall, 2 = courtyard open air (no ceiling), 3 = low window wall
    private val rawGrid = listOf(
        "111111111111111111111111", // 0 North outer wall
        "100001000001000001000001", // 1 Bath(1-4) | 1A(6-10) | Library(12-16) | Principal(18-22)
        "100001000001000001000001", // 2
        "100001000001000001000001", // 3
        "100001000001000001000001", // 4
        "110111110111110111110111", // 5 Doors: col 2, 8, 14, 20
        "100000000000000000000001", // 6 North Corridor (West <-> East)
        "100000000000000000000001", // 7
        "111011132023113202110111", // 8 2B door(3) | Courtyard open arches(9,16) | Cafeteria door(20)
        "100001322222222223000001", // 9 Class 2B(1-4) | Courtyard(7-16) | Cafeteria(18-22)
        "100001322222222223000001", // 10
        "100001322222222223000001", // 11
        "111011132023113202110111", // 12 Doors to South Corridor
        "100000000000000000000001", // 13 South Corridor
        "100001000000000000000001", // 14 Janitor(1-4) | Entrance Lobby (6-17) | East Lobby (18-22)
        "100000000000000000000001", // 15 Open wide doorway into Janitor at row 15 col 5
        "100001000000000000000001", // 16
        "111111111110011111111111"  // 17 Exit double doors at col 11..12
    )

    fun cellAt(col: Int, row: Int): Int {
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return 1
        return rawGrid[row][col].digitToInt()
    }

    fun isWalkableTile(col: Int, row: Int): Boolean {
        val c = cellAt(col, row)
        return c == 0 || c == 2
    }

    fun isOutdoor(col: Int, row: Int): Boolean = cellAt(col, row) == 2

    fun zoneAt(x: Float, z: Float): SchoolZone {
        val col = floor(x / TILE).toInt().coerceIn(0, COLS - 1)
        val row = floor(z / TILE).toInt().coerceIn(0, ROWS - 1)
        return when {
            row in 1..4 && col in 1..4 -> SchoolZone.BATHROOM
            row in 1..4 && col in 6..10 -> SchoolZone.CLASS_1A
            row in 1..4 && col in 12..16 -> SchoolZone.LIBRARY
            row in 1..4 && col in 18..22 -> SchoolZone.PRINCIPAL
            row in 5..7 && col <= 11 -> SchoolZone.WEST_HALL
            row in 5..7 && col >= 12 -> SchoolZone.EAST_HALL
            row in 9..11 && col in 1..4 -> SchoolZone.CLASS_2B
            row in 8..12 && col in 7..16 -> SchoolZone.COURTYARD
            row in 9..11 && col in 18..22 -> SchoolZone.CAFETERIA
            row in 14..16 && col in 1..4 -> SchoolZone.JANITOR
            row in 14..17 && col in 9..15 -> SchoolZone.ENTRANCE
            col <= 10 -> SchoolZone.WEST_HALL
            else -> SchoolZone.EAST_HALL
        }
    }

    val walls: List<WallRect> by lazy {
        val list = mutableListOf<WallRect>()
        for (r in 0 until ROWS) {
            for (c in 0 until COLS) {
                val cell = cellAt(c, r)
                if (cell == 1 || cell == 3) {
                    list.add(
                        WallRect(
                            minX = c * TILE,
                            minZ = r * TILE,
                            maxX = (c + 1) * TILE,
                            maxZ = (r + 1) * TILE,
                            height = if (cell == 3) 1.25f else WALL_H,
                            isWindow = cell == 3
                        )
                    )
                }
            }
        }
        list
    }

    val solidProps: MutableList<PropBox> = mutableListOf()

    val props: List<PropBox> by lazy {
        val p = mutableListOf<PropBox>()
        solidProps.clear()

        fun add(box: PropBox) {
            p.add(box)
            if (box.solid) solidProps.add(box)
        }

        // === BAÑO DE NIÑAS (col 1..4, row 1..4 => x:2..10, z:2..10) ===
        // 3 Stall partitions along north wall (z: 2.2..4.6)
        for (i in 0..3) {
            val sx = 2.4f + i * 1.9f
            add(PropBox(sx, 1.0f, 3.2f, 0.14f, 2.0f, 2.0f, TEX_WALL_BATH, 0.65f, 0.72f, 0.70f, solid = true))
        }
        // Toilets inside stalls
        for (i in 0..2) {
            val tx = 3.35f + i * 1.9f
            add(PropBox(tx, 0.25f, 2.55f, 0.45f, 0.50f, 0.56f, TEX_TILE_BATH, 0.92f, 0.93f, 0.95f))
            add(PropBox(tx, 0.65f, 2.30f, 0.44f, 0.48f, 0.22f, TEX_TILE_BATH, 0.90f, 0.92f, 0.95f))
        }
        // Sinks & mirrors on east bathroom wall (x ~ 9.4)
        for (i in 0..2) {
            val sz = 4.6f + i * 1.6f
            add(PropBox(9.4f, 0.82f, sz, 0.72f, 0.28f, 0.78f, TEX_TILE_BATH, 0.92f, 0.95f, 0.96f, solid = true))
            add(PropBox(9.88f, 1.68f, sz, 0.08f, 1.05f, 0.92f, TEX_LOCKER, 0.72f, 0.82f, 0.86f))
        }
        // Bathroom mop bucket & trash can
        add(PropBox(2.6f, 0.34f, 7.6f, 0.48f, 0.68f, 0.48f, TEX_LOCKER, 0.25f, 0.42f, 0.48f))
        add(PropBox(2.6f, 0.25f, 8.5f, 0.45f, 0.50f, 0.45f, TEX_WOOD, 0.85f, 0.72f, 0.24f))

        // === SALÓN 1°A (col 6..10, row 1..4 => x:12..22, z:2..10) ===
        // Chalkboard on north wall
        add(PropBox(17.0f, 1.85f, 2.15f, 5.2f, 1.8f, 0.14f, TEX_CHALKBOARD, 0.9f, 0.95f, 0.9f))
        // Teacher desk
        add(PropBox(14.5f, 0.45f, 3.6f, 1.9f, 0.9f, 0.95f, TEX_WOOD, 0.76f, 0.54f, 0.34f, solid = true))
        // Student desks & chairs (2x3)
        for (rowIdx in 0..1) {
            for (colIdx in 0..2) {
                val dx = 13.8f + colIdx * 2.5f
                val dz = 6.0f + rowIdx * 2.1f
                add(PropBox(dx, 0.38f, dz, 1.15f, 0.76f, 0.75f, TEX_WOOD, 0.86f, 0.66f, 0.42f, solid = true))
                add(PropBox(dx, 0.22f, dz + 0.62f, 0.52f, 0.44f, 0.46f, TEX_WOOD, 0.62f, 0.44f, 0.28f))
            }
        }
        // Bookshelf corner
        add(PropBox(21.4f, 1.1f, 3.8f, 0.7f, 2.2f, 2.2f, TEX_BOOKS, 0.9f, 0.85f, 0.8f, solid = true))

        // === BIBLIOTECA (col 12..16, row 1..4 => x:24..34, z:2..10) ===
        // Tall bookshelves
        add(PropBox(25.1f, 1.25f, 4.4f, 0.85f, 2.5f, 3.8f, TEX_BOOKS, 0.86f, 0.74f, 0.62f, solid = true))
        add(PropBox(28.0f, 1.25f, 2.7f, 4.2f, 2.5f, 0.8f, TEX_BOOKS, 0.82f, 0.72f, 0.58f, solid = true))
        add(PropBox(32.9f, 1.25f, 4.6f, 0.85f, 2.5f, 3.8f, TEX_BOOKS, 0.84f, 0.70f, 0.58f, solid = true))
        // Reading tables
        add(PropBox(29.0f, 0.44f, 6.4f, 2.8f, 0.88f, 1.2f, TEX_WOOD, 0.70f, 0.48f, 0.30f, solid = true))
        add(PropBox(26.5f, 0.44f, 8.2f, 2.0f, 0.88f, 1.1f, TEX_WOOD, 0.72f, 0.50f, 0.32f, solid = true))

        // === DIRECCIÓN DEL DIRECTOR (col 18..22, row 1..4 => x:36..46, z:2..10) ===
        // Grand wooden executive desk (KEY sits on top!)
        add(PropBox(41.0f, 0.48f, 4.0f, 3.0f, 0.96f, 1.25f, TEX_WOOD, 0.58f, 0.34f, 0.20f, solid = true))
        // Leather chair behind desk
        add(PropBox(41.0f, 0.62f, 2.85f, 0.9f, 1.24f, 0.75f, TEX_DOOR, 0.24f, 0.14f, 0.12f))
        // Trophy cabinet & filing cabinets
        add(PropBox(37.1f, 1.2f, 4.8f, 0.8f, 2.4f, 3.2f, TEX_LOCKER, 0.72f, 0.62f, 0.42f, solid = true))
        add(PropBox(44.9f, 0.95f, 4.2f, 0.8f, 1.9f, 2.6f, TEX_LOCKER, 0.44f, 0.48f, 0.52f, solid = true))
        // Golden Master Key visual glow on Principal desk
        add(PropBox(41.6f, 1.05f, 4.0f, 0.36f, 0.12f, 0.24f, TEX_KEY_GLOW, 1f, 0.85f, 0.28f))
        // Diploma frames on north wall
        add(PropBox(39.4f, 2.0f, 2.12f, 0.9f, 0.7f, 0.08f, TEX_WOOD, 0.88f, 0.76f, 0.48f))
        add(PropBox(42.6f, 2.0f, 2.12f, 0.9f, 0.7f, 0.08f, TEX_WOOD, 0.88f, 0.76f, 0.48f))

        // === PASILLOS (NORTE: z 12..16, SUR: z 26..28) — LOCKERS & BENCHES ===
        val lockerXNorth = listOf(3.0f, 9.6f, 12.6f, 20.6f, 23.8f, 31.6f, 34.8f, 43.2f)
        for (lx in lockerXNorth) {
            add(PropBox(lx, 1.05f, 12.55f, 1.9f, 2.1f, 0.75f, TEX_LOCKER, 0.32f, 0.52f, 0.72f, solid = true))
        }
        // Hallway wooden benches
        add(PropBox(14.0f, 0.26f, 15.2f, 2.0f, 0.52f, 0.58f, TEX_WOOD, 0.68f, 0.48f, 0.30f))
        add(PropBox(33.0f, 0.26f, 15.2f, 2.0f, 0.52f, 0.58f, TEX_WOOD, 0.68f, 0.48f, 0.30f))

        // === SALÓN 2°B (col 1..4, row 9..11 => x:2..10, z:18..24) ===
        add(PropBox(2.2f, 1.8f, 21.0f, 0.14f, 1.7f, 3.8f, TEX_CHALKBOARD, 0.9f, 0.95f, 0.9f))
        for (r in 0..1) {
            for (c in 0..1) {
                add(PropBox(4.8f + c * 2.4f, 0.38f, 19.6f + r * 2.4f, 1.1f, 0.76f, 0.72f, TEX_WOOD, 0.84f, 0.64f, 0.40f, solid = true))
            }
        }

        // === PATIO CENTRAL (col 7..16, row 9..11 => x:14..34, z:18..24) ===
        // Tree trunk + canopy
        add(PropBox(20.0f, 1.4f, 21.0f, 0.65f, 2.8f, 0.65f, TEX_WOOD, 0.42f, 0.28f, 0.18f, solid = true))
        add(PropBox(20.0f, 3.4f, 21.0f, 3.6f, 2.1f, 3.6f, TEX_GRASS, 0.20f, 0.46f, 0.24f))
        add(PropBox(20.0f, 4.7f, 21.0f, 2.2f, 1.3f, 2.2f, TEX_GRASS, 0.25f, 0.54f, 0.28f))
        // Patio bench
        add(PropBox(27.0f, 0.28f, 21.0f, 2.6f, 0.56f, 0.7f, TEX_WOOD, 0.66f, 0.46f, 0.28f, solid = true))
        // Basketball hoop post
        add(PropBox(31.8f, 1.8f, 21.0f, 0.26f, 3.6f, 0.26f, TEX_LOCKER, 0.55f, 0.58f, 0.62f, solid = true))
        add(PropBox(31.3f, 3.1f, 21.0f, 0.14f, 1.1f, 1.5f, TEX_TILE_BATH, 0.92f, 0.92f, 0.94f))
        add(PropBox(30.95f, 2.75f, 21.0f, 0.48f, 0.08f, 0.48f, TEX_KEY_GLOW, 0.92f, 0.36f, 0.16f))

        // === CAFETERÍA (col 18..22, row 9..11 => x:36..46, z:18..24) ===
        // Serving counter
        add(PropBox(44.2f, 0.55f, 21.0f, 1.2f, 1.1f, 4.6f, TEX_LOCKER, 0.78f, 0.80f, 0.82f, solid = true))
        // Long dining tables
        add(PropBox(39.4f, 0.40f, 19.6f, 3.6f, 0.80f, 1.0f, TEX_WOOD, 0.85f, 0.78f, 0.62f, solid = true))
        add(PropBox(39.4f, 0.40f, 22.4f, 3.6f, 0.80f, 1.0f, TEX_WOOD, 0.85f, 0.78f, 0.62f, solid = true))

        // === CONSERJERÍA (col 1..4, row 14..16 => x:2..10, z:28..34) ===
        add(PropBox(3.0f, 1.1f, 29.8f, 0.8f, 2.2f, 2.8f, TEX_LOCKER, 0.44f, 0.48f, 0.46f, solid = true))
        add(PropBox(6.8f, 1.35f, 28.4f, 0.9f, 1.2f, 0.35f, TEX_LOCKER, 0.55f, 0.25f, 0.24f)) // Breaker box

        // === ENTRADA PRINCIPAL (col 9..14, row 14..17 => x:18..30, z:28..34) ===
        // Reception desk
        add(PropBox(16.6f, 0.52f, 31.8f, 2.8f, 1.04f, 1.0f, TEX_WOOD, 0.56f, 0.38f, 0.24f, solid = true))
        // Padlocked Double Exit Doors (at row 17, col 11..12 => x:22..26, z:34)
        add(PropBox(24.0f, 1.45f, 34.8f, 3.9f, 2.9f, 0.36f, TEX_DOOR, 0.48f, 0.34f, 0.24f, solid = true))
        // Glowing EXIT sign above doors
        add(PropBox(24.0f, 3.15f, 34.5f, 1.2f, 0.38f, 0.14f, TEX_KEY_GLOW, 0.20f, 0.96f, 0.45f))
        // East lobby bench
        add(PropBox(35.0f, 0.26f, 32.8f, 2.4f, 0.52f, 0.65f, TEX_WOOD, 0.62f, 0.42f, 0.26f))

        p
    }

    val lights: List<LightFixture> = listOf(
        LightFixture(5.5f, 3.45f, 5.5f, 0.72f, 0.95f, 0.92f, 1.3f, SchoolZone.BATHROOM),
        LightFixture(17.0f, 3.45f, 6.0f, 1.0f, 0.92f, 0.76f, 2.1f, SchoolZone.CLASS_1A),
        LightFixture(29.0f, 3.45f, 6.0f, 0.96f, 0.88f, 0.68f, 3.4f, SchoolZone.LIBRARY),
        LightFixture(41.0f, 3.45f, 5.2f, 1.0f, 0.86f, 0.58f, 4.7f, SchoolZone.PRINCIPAL),
        LightFixture(11.0f, 3.45f, 14.0f, 0.80f, 0.92f, 1.0f, 0.8f, SchoolZone.WEST_HALL),
        LightFixture(24.0f, 3.45f, 14.0f, 0.84f, 0.92f, 0.96f, 5.9f, SchoolZone.WEST_HALL),
        LightFixture(38.0f, 3.45f, 14.0f, 0.80f, 0.92f, 0.98f, 6.4f, SchoolZone.EAST_HALL),
        LightFixture(6.0f, 3.45f, 21.0f, 0.98f, 0.88f, 0.70f, 7.2f, SchoolZone.CLASS_2B),
        LightFixture(41.0f, 3.45f, 21.0f, 1.0f, 0.90f, 0.72f, 8.1f, SchoolZone.CAFETERIA),
        LightFixture(6.0f, 3.45f, 31.0f, 0.78f, 0.86f, 0.90f, 9.0f, SchoolZone.JANITOR),
        LightFixture(24.0f, 3.45f, 31.5f, 0.86f, 0.96f, 0.86f, 2.9f, SchoolZone.ENTRANCE),
        LightFixture(38.0f, 3.45f, 30.5f, 0.82f, 0.90f, 0.96f, 4.1f, SchoolZone.EAST_HALL)
    )

    val cctvCameras: List<CctvCameraDef> = listOf(
        CctvCameraDef(0, "CAM-01", "Baño de Niñas", SchoolZone.BATHROOM, 9.2f, 2.95f, 9.1f, 222f, -18f),
        CctvCameraDef(1, "CAM-02", "Pasillo Oeste", SchoolZone.WEST_HALL, 4.0f, 2.95f, 13.8f, 90f, -12f),
        CctvCameraDef(2, "CAM-03", "Salón 1°A / Biblioteca", SchoolZone.LIBRARY, 24.4f, 2.95f, 8.8f, 42f, -15f),
        CctvCameraDef(3, "CAM-04", "Patio Central", SchoolZone.COURTYARD, 16.0f, 3.35f, 18.8f, 108f, -18f),
        CctvCameraDef(4, "CAM-05", "Cafetería / Este", SchoolZone.CAFETERIA, 45.0f, 2.95f, 18.6f, 232f, -14f),
        CctvCameraDef(5, "CAM-06", "Dirección del Director", SchoolZone.PRINCIPAL, 36.8f, 2.95f, 8.6f, 40f, -14f)
    )

    val npcBuddies: List<NpcBuddy> = listOf(
        // Mateo hiding behind reading table in Library
        NpcBuddy("mateo", "Mateo", 27.6f, 4.1f, 180f, 0.25f, 0.56f, 0.82f, SchoolZone.LIBRARY),
        // Sofía watching near Salón 2°B doorway
        NpcBuddy("sofia", "Sofía", 4.1f, 22.8f, 45f, 0.82f, 0.42f, 0.58f, SchoolZone.CLASS_2B)
    )

    fun initialNotes(): List<StoryNote> = listOf(
        StoryNote(
            id = "note_bath",
            title = "Nota en el espejo del baño",
            author = "Sofía",
            locationLabel = "Baño de Niñas",
            content = "Luisa, si despiertas ahí: NO GRITES. Carrie cambió a las 2:30. Ahora imita la voz de una niña para que salgamos. Si escuchas llantos, mírala primero en las cámaras."
        ),
        StoryNote(
            id = "note_1a",
            title = "Recado en el pizarrón de 1°A",
            author = "Sofía",
            locationLabel = "Salón 1°A",
            content = "Cerraron la entrada principal con candado. La única llave de respaldo está en el escritorio de la Dirección, hasta el otro lado del pasillo este."
        ),
        StoryNote(
            id = "note_lib",
            title = "Apunte de Mateo",
            author = "Mateo",
            locationLabel = "Biblioteca",
            content = "Llevé un registro de sus rondas: cada vez que suena la caja de luz en Conserjería se distrae unos segundos. Úsalo si te acorrala cerca de la Dirección."
        ),
        StoryNote(
            id = "note_jan",
            title = "Bitácora de Don Héctor",
            author = "Don Héctor",
            locationLabel = "Conserjería",
            content = "Las cámaras siguen activas con batería solar. Carrie dejó de responder a su nombre a las 14:30... pero todavía usa su listón rojo. Cuando oscurece se vuelve más rápida."
        ),
        StoryNote(
            id = "note_prin",
            title = "Sello del Director",
            author = "Director",
            locationLabel = "Dirección",
            content = "Llave maestra guardada bajo el expediente. La puerta principal abre con ella. Que ningún niño se quede después del anochecer."
        )
    )

    fun initialInteractables(): List<WorldInteractable> = listOf(
        WorldInteractable("stall_1", "Puerta del cubículo 1 (Esconderse)", 3.35f, 1.2f, 4.3f, 1.9f, InteractableType.STALL_DOOR, isOpen = true),
        WorldInteractable("stall_2", "Puerta del cubículo 2 (Esconderse)", 5.25f, 1.2f, 4.3f, 1.9f, InteractableType.STALL_DOOR, isOpen = false),
        WorldInteractable("stall_3", "Puerta del cubículo 3 (Esconderse)", 7.15f, 1.2f, 4.3f, 1.9f, InteractableType.STALL_DOOR, isOpen = false),
        WorldInteractable("sink_bath", "Llave del lavabo (Hacer agua / Distracción)", 8.9f, 1.1f, 6.2f, 1.9f, InteractableType.SINK_FAUCET),
        WorldInteractable("note_bath", "Leer nota de Sofía", 9.0f, 1.4f, 4.6f, 2.0f, InteractableType.NOTE, noteId = "note_bath"),
        WorldInteractable("locker_w", "Casillero #14 (Esconderse)", 12.6f, 1.2f, 13.3f, 2.1f, InteractableType.LOCKER),
        WorldInteractable("note_1a", "Leer pizarrón de 1°A", 17.0f, 1.5f, 3.3f, 2.4f, InteractableType.NOTE, noteId = "note_1a"),
        WorldInteractable("note_lib", "Leer apunte de Mateo", 27.6f, 1.2f, 5.2f, 2.3f, InteractableType.NOTE, noteId = "note_lib"),
        WorldInteractable("breaker_jan", "Bajar palanca de luz (Distraer a Carrie)", 6.8f, 1.3f, 29.2f, 2.2f, InteractableType.BREAKER_BOX),
        WorldInteractable("note_jan", "Leer bitácora de Don Héctor", 4.0f, 1.2f, 30.2f, 2.1f, InteractableType.NOTE, noteId = "note_jan"),
        WorldInteractable("bell_caf", "Timbre de emergencia (Señuelo)", 43.2f, 1.3f, 21.0f, 2.2f, InteractableType.BELL_SWITCH),
        WorldInteractable("principal_key", "Tomar Llave Principal", 41.4f, 1.1f, 4.9f, 2.5f, InteractableType.PRINCIPAL_KEY_DESK),
        WorldInteractable("note_prin", "Leer aviso del Director", 40.2f, 1.1f, 4.9f, 2.3f, InteractableType.NOTE, noteId = "note_prin"),
        WorldInteractable("exit_door", "Puerta Principal (Candado)", 24.0f, 1.4f, 33.8f, 2.8f, InteractableType.MAIN_EXIT_DOOR)
    )

    val patrolWaypoints: List<Pair<Float, Float>> = listOf(
        17.0f to 14.0f, // West hall center
        30.0f to 14.0f, // East hall center
        40.0f to 14.0f, // Near principal entrance
        41.0f to 6.8f,  // Inside principal office
        29.0f to 7.4f,  // Library
        17.0f to 7.2f,  // Class 1A
        7.0f to 14.0f,  // Outside bathroom
        23.0f to 21.0f, // Courtyard
        40.0f to 21.0f, // Cafeteria
        30.0f to 27.0f, // South corridor east
        15.0f to 27.0f, // South corridor west
        6.0f to 22.0f   // Class 2B
    )

    fun collides(x: Float, z: Float, radius: Float = 0.44f): Boolean {
        if (x < radius || x > WORLD_W - radius || z < radius || z > WORLD_D - radius) return true
        for (w in walls) {
            if (x + radius > w.minX && x - radius < w.maxX && z + radius > w.minZ && z - radius < w.maxZ) {
                return true
            }
        }
        for (b in solidProps) {
            val minX = b.x - b.w * 0.5f
            val maxX = b.x + b.w * 0.5f
            val minZ = b.z - b.d * 0.5f
            val maxZ = b.z + b.d * 0.5f
            if (x + radius > minX && x - radius < maxX && z + radius > minZ && z - radius < maxZ) {
                return true
            }
        }
        return false
    }

    /**
     * Grid BFS shortest path from (startX, startZ) to (goalX, goalZ).
     * Keeps Carrie moving smoothly around walls and through doorways.
     */
    fun findNextStep(startX: Float, startZ: Float, goalX: Float, goalZ: Float): Pair<Float, Float> {
        val sc = floor(startX / TILE).toInt().coerceIn(0, COLS - 1)
        val sr = floor(startZ / TILE).toInt().coerceIn(0, ROWS - 1)
        val gc = floor(goalX / TILE).toInt().coerceIn(0, COLS - 1)
        val gr = floor(goalZ / TILE).toInt().coerceIn(0, ROWS - 1)
        if (sc == gc && sr == gr) return goalX to goalZ

        val visited = Array(ROWS) { BooleanArray(COLS) }
        val parent = Array(ROWS) { arrayOfNulls<Pair<Int, Int>>(COLS) }
        val q = ArrayDeque<Pair<Int, Int>>()
        q.add(sc to sr)
        visited[sr][sc] = true

        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        var found = false
        while (q.isNotEmpty()) {
            val (c, r) = q.removeFirst()
            if (c == gc && r == gr) {
                found = true
                break
            }
            for ((dc, dr) in dirs) {
                val nc = c + dc
                val nr = r + dr
                if (nc in 0 until COLS && nr in 0 until ROWS && !visited[nr][nc] && isWalkableTile(nc, nr)) {
                    visited[nr][nc] = true
                    parent[nr][nc] = c to r
                    q.add(nc to nr)
                }
            }
        }
        if (!found) {
            // Fall back to direct vector if target tile is inside furniture/wall
            return goalX to goalZ
        }
        var cur = gc to gr
        var prev = parent[cur.second][cur.first]
        while (prev != null && !(prev.first == sc && prev.second == sr)) {
            cur = prev
            prev = parent[cur.second][cur.first]
        }
        return (cur.first * TILE + TILE * 0.5f) to (cur.second * TILE + TILE * 0.5f)
    }

    fun hasLineOfSight(x1: Float, z1: Float, x2: Float, z2: Float): Boolean {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.5f) return true
        val steps = (dist / 0.6f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = x1 + (x2 - x1) * t
            val sz = z1 + (z2 - z1) * t
            val c = floor(sx / TILE).toInt().coerceIn(0, COLS - 1)
            val r = floor(sz / TILE).toInt().coerceIn(0, ROWS - 1)
            if (cellAt(c, r) == 1) return false
        }
        return true
    }

    fun isPointInCameraFov(cam: CctvCameraDef, tx: Float, tz: Float): Boolean {
        val d = hypot(tx - cam.x, tz - cam.z)
        if (d > 14f) return false
        val angleToTarget = Math.toDegrees(kotlin.math.atan2((tx - cam.x).toDouble(), -(tz - cam.z).toDouble())).toFloat()
        var diff = (angleToTarget - cam.yawDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return abs(diff) < 52f && hasLineOfSight(cam.x, cam.z, tx, tz)
    }
}
