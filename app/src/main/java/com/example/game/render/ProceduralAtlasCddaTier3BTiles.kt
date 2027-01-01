package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintRect64

/**
 * Paints 12 dedicated 64x64 cel-shaded Tier 3B block tiles (327..338):
 * Bear Trap, Nailboard, Caltrops, Tripwire Alarm, Reinforced Barricade,
 * Solar Panel Array, Storage Battery Bank, Fuel Generator, Powered Worklight,
 * Powered Minifridge, Charging Station, and Autodoc Rig.
 */
internal object ProceduralAtlasCddaTier3BTiles {
    fun paint(c: AtlasCanvas) {
        paintBearTrap(c, CddaTileId.BEAR_TRAP)
        paintNailboard(c, CddaTileId.NAILBOARD_TRAP)
        paintCaltrops(c, CddaTileId.CALTROPS)
        paintTripwire(c, CddaTileId.TRIPWIRE_ALARM)
        paintReinforcedBarricade(c, CddaTileId.REINFORCED_BARRICADE)
        paintSolarPanel(c, CddaTileId.SOLAR_PANEL)
        paintBatteryBank(c, CddaTileId.BATTERY_BANK)
        paintFuelGenerator(c, CddaTileId.FUEL_GENERATOR)
        paintWorklight(c, CddaTileId.POWERED_WORKLIGHT)
        paintMinifridge(c, CddaTileId.POWERED_MINIFRIDGE)
        paintChargingStation(c, CddaTileId.CHARGING_STATION)
        paintAutodocRig(c, CddaTileId.AUTODOC_RIG)
        paintRainFunnel(c, CddaTileId.RAIN_FUNNEL)
        paintSmokingRack(c, CddaTileId.SMOKING_RACK)
        paintAshDebris(c, CddaTileId.ASH_DEBRIS)
        paintButcherRack(c, CddaTileId.BUTCHER_RACK)
        paintRainPuddle(c, CddaTileId.RAIN_PUDDLE)
        paintPorcelainFixture(c, CddaTileId.TOILET_PORCELAIN, isSink = false)
        paintPorcelainFixture(c, CddaTileId.SINK_PORCELAIN, isSink = true)
        paintFuelBarrelSide(c, CddaTileId.FUEL_BARREL_SIDE)
        paintFuelBarrelTop(c, CddaTileId.FUEL_BARREL_TOP)
        paintGasPumpFront(c, CddaTileId.GAS_PUMP_FRONT)
        paintBloodDecal(c, CddaTileId.BLOOD_DECAL)
        paintBrassCasingDecal(c, CddaTileId.BRASS_CASING_DECAL)
        paintWoodFurnitureDark(c, CddaTileId.WOOD_FURNITURE_DARK)
        paintSofaFabric(c, CddaTileId.SOFA_FABRIC)
        paintBedQuilt(c, CddaTileId.BED_QUILT)
        paintBedPillow(c, CddaTileId.BED_PILLOW)
        paintCounterTop(c, CddaTileId.COUNTER_TOP)
        paintCounterCabinet(c, CddaTileId.COUNTER_CABINET)
        paintDresserFront(c, CddaTileId.DRESSER_FRONT)
        paintBathtubPorcelain(c, CddaTileId.BATHTUB_PORCELAIN)
        paintDeskTop(c, CddaTileId.DESK_TOP)
        paintCeilingLampGlow(c, CddaTileId.CEILING_LAMP_GLOW)
    }

    private fun paintBearTrap(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF282F38.toInt(), 0xFF39424E.toInt(), 0xFF4B5665.toInt(), 3271, period = 6)
        c.clearHeightTile(tid, 0.45f)
        c.paintCircle64(tid, 32f, 32f, 22f, 0xFF1F262E.toInt())
        c.paintCircle64(tid, 32f, 32f, 18f, 0xFF6B7785.toInt())
        c.paintCircle64(tid, 32f, 32f, 12f, 0xFF1E242B.toInt())
        c.paintCircle64(tid, 32f, 32f, 7f, 0xFFB83A32.toInt())
        for (i in 0 until 8) {
            val ang = i * Math.PI / 4.0
            val tx = (32f + kotlin.math.cos(ang) * 15f).toFloat()
            val ty = (32f + kotlin.math.sin(ang) * 15f).toFloat()
            c.paintCircle64(tid, tx, ty, 2.8f, 0xFFD9E3EE.toInt())
        }
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintNailboard(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF543820.toInt(), 0xFF7B5434.toInt(), 0xFF9C6D46.toInt(), 3281, period = 7)
        c.clearHeightTile(tid, 0.50f)
        c.paintLine64(tid, 0f, 20f, 63f, 20f, 1.4f, 0xFF3B2614.toInt())
        c.paintLine64(tid, 0f, 44f, 63f, 44f, 1.4f, 0xFF3B2614.toInt())
        for (y in listOf(12f, 32f, 52f)) {
            for (x in listOf(12f, 26f, 40f, 54f)) {
                c.paintCircle64(tid, x, y, 2.8f, 0xFF282F38.toInt())
                c.paintCircle64(tid, x - 0.5f, y - 0.5f, 1.7f, 0xFFCFD8E3.toInt())
            }
        }
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintCaltrops(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF2E343D.toInt(), 0xFF3F4652.toInt(), 0xFF505968.toInt(), 3291, period = 5)
        c.clearHeightTile(tid, 0.44f)
        val pts = listOf(14f to 16f, 46f to 18f, 30f to 32f, 18f to 48f, 48f to 46f)
        for ((px, py) in pts) {
            c.paintLine64(tid, px - 6f, py + 5f, px + 6f, py + 5f, 1.8f, 0xFF1E242B.toInt())
            c.paintLine64(tid, px, py - 6f, px - 5f, py + 5f, 1.8f, 0xFFAEB9C7.toInt())
            c.paintLine64(tid, px, py - 6f, px + 5f, py + 5f, 1.8f, 0xFFE2E8F0.toInt())
        }
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintTripwire(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF2B313B.toInt(), 0xFF3A424F.toInt(), 0xFF4B5565.toInt(), 3301, period = 6)
        c.clearHeightTile(tid, 0.46f)
        // Left & right hazard stakes + taut amber/crimson wire
        c.paintRect64(tid, 6f, 18f, 14f, 46f, 1.0f, 0xFF475569.toInt())
        c.paintRect64(tid, 50f, 18f, 58f, 46f, 1.0f, 0xFF475569.toInt())
        c.paintRect64(tid, 7f, 20f, 13f, 28f, 1.0f, 0xFFF59E0B.toInt())
        c.paintRect64(tid, 51f, 20f, 57f, 28f, 1.0f, 0xFFF59E0B.toInt())
        c.paintLine64(tid, 12f, 32f, 52f, 32f, 1.6f, 0xFFEF4444.toInt())
        c.paintCircle64(tid, 32f, 32f, 4.5f, 0xFFEF4444.toInt())
        c.paintCircle64(tid, 32f, 32f, 2.2f, 0xFFFEF08A.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintReinforcedBarricade(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF4A311C.toInt(), 0xFF6E4A2C.toInt(), 0xFF8C603A.toInt(), 3311, period = 7)
        c.clearHeightTile(tid, 0.62f)
        for (y in listOf(16f, 32f, 48f)) {
            c.paintLine64(tid, 0f, y, 63f, y, 1.8f, 0xFF2F1E10.toInt())
        }
        // Heavy steel X-brace & corner bolts
        c.paintLine64(tid, 4f, 4f, 60f, 60f, 3.2f, 0xFF282F38.toInt())
        c.paintLine64(tid, 60f, 4f, 4f, 60f, 3.2f, 0xFF282F38.toInt())
        c.paintLine64(tid, 4f, 4f, 60f, 60f, 1.6f, 0xFF94A3B8.toInt())
        c.paintLine64(tid, 60f, 4f, 4f, 60f, 1.6f, 0xFF94A3B8.toInt())
        c.paintRect64(tid, 0f, 0f, 64f, 6f, 0f, 0xFF475569.toInt())
        c.paintRect64(tid, 0f, 58f, 64f, 64f, 0f, 0xFF475569.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintSolarPanel(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF0C2A4A.toInt(), 0xFF1A4678.toInt(), 0xFF2762A6.toInt(), 3321, period = 6)
        c.clearHeightTile(tid, 0.68f)
        // Aluminum frame perimeter
        c.paintRect64(tid, 0f, 0f, 64f, 4f, 0f, 0xFFB4C2D1.toInt())
        c.paintRect64(tid, 0f, 60f, 64f, 64f, 0f, 0xFF7D8FA3.toInt())
        c.paintRect64(tid, 0f, 0f, 4f, 64f, 0f, 0xFFB4C2D1.toInt())
        c.paintRect64(tid, 60f, 0f, 64f, 64f, 0f, 0xFF7D8FA3.toInt())
        // Photovoltaic cell grid
        for (x in listOf(16f, 32f, 48f)) c.paintLine64(tid, x, 4f, x, 60f, 1.2f, 0xFFE2E8F0.toInt())
        for (y in listOf(20f, 42f)) c.paintLine64(tid, 4f, y, 60f, y, 1.2f, 0xFFE2E8F0.toInt())
        c.paintLine64(tid, 8f, 10f, 26f, 10f, 2.0f, 0xFF7DD3FC.toInt())
        c.paintLine64(tid, 36f, 28f, 54f, 28f, 1.6f, 0xFF38BDF8.toInt())
        c.paintHeightRect64(tid, 4f, 4f, 60f, 60f, 1.0f, 0.58f)
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintBatteryBank(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF28323E.toInt(), 0xFF394657.toInt(), 0xFF4D5E73.toInt(), 3331, period = 6)
        c.clearHeightTile(tid, 0.62f)
        c.paintRect64(tid, 8f, 10f, 56f, 54f, 2.0f, 0xFF1A222B.toInt())
        // Segmented glowing emerald/cyan charge bars
        c.paintRect64(tid, 14f, 40f, 50f, 48f, 1.0f, 0xFF34D399.toInt())
        c.paintRect64(tid, 14f, 28f, 50f, 36f, 1.0f, 0xFF34D399.toInt())
        c.paintRect64(tid, 14f, 16f, 50f, 24f, 1.0f, 0xFF22D3EE.toInt())
        c.paintRect64(tid, 12f, 4f, 24f, 9f, 0f, 0xFFEF4444.toInt())
        c.paintRect64(tid, 40f, 4f, 52f, 9f, 0f, 0xFF22D3EE.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintFuelGenerator(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF2C323B.toInt(), 0xFF3C4450.toInt(), 0xFF4E5766.toInt(), 3341, period = 6)
        c.clearHeightTile(tid, 0.60f)
        // Red industrial engine hood
        c.paintRect64(tid, 6f, 6f, 58f, 26f, 2.0f, 0xFFB91C1C.toInt())
        c.paintRect64(tid, 8f, 8f, 56f, 15f, 1.0f, 0xFFEF4444.toInt())
        // Vent louvres
        for (y in listOf(32f, 38f, 44f, 50f)) {
            c.paintLine64(tid, 10f, y, 40f, y, 2.0f, 0xFF1A2029.toInt())
        }
        // Amber power indicator gauge
        c.paintCircle64(tid, 49f, 41f, 7f, 0xFF1A2029.toInt())
        c.paintCircle64(tid, 49f, 41f, 4.8f, 0xFFF59E0B.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintWorklight(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF3F3B20.toInt(), 0xFF78681C.toInt(), 0xFFCA8A04.toInt(), 3351, period = 6)
        c.clearHeightTile(tid, 0.64f)
        c.paintRect64(tid, 8f, 10f, 56f, 54f, 3.0f, 0xFFF59E0B.toInt())
        c.paintRect64(tid, 13f, 15f, 51f, 49f, 2.0f, 0xFFFEF08A.toInt())
        c.paintRect64(tid, 19f, 21f, 45f, 43f, 1.0f, 0xFFFFFFFF.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintMinifridge(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF9FB0C4.toInt(), 0xFFC8D6E5.toInt(), 0xFFE6EEF6.toInt(), 3361, period = 8)
        c.clearHeightTile(tid, 0.60f)
        c.paintLine64(tid, 4f, 24f, 60f, 24f, 2.0f, 0xFF475569.toInt())
        c.paintRect64(tid, 48f, 10f, 54f, 20f, 1.0f, 0xFF334155.toInt())
        c.paintRect64(tid, 48f, 30f, 54f, 48f, 1.0f, 0xFF334155.toInt())
        // Frost emblem
        c.paintCircle64(tid, 26f, 42f, 9f, 0xFF0EA5E9.toInt())
        c.paintLine64(tid, 26f, 35f, 26f, 49f, 1.8f, 0xFFFFFFFF.toInt())
        c.paintLine64(tid, 19f, 42f, 33f, 42f, 1.8f, 0xFFFFFFFF.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintChargingStation(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF1F2834.toInt(), 0xFF2E3B4C.toInt(), 0xFF3E4F66.toInt(), 3371, period = 6)
        c.clearHeightTile(tid, 0.58f)
        c.paintCircle64(tid, 32f, 32f, 20f, 0xFF22D3EE.toInt())
        c.paintCircle64(tid, 32f, 32f, 14f, 0xFF0F172A.toInt())
        c.paintLine64(tid, 35f, 20f, 26f, 33f, 2.6f, 0xFFFFFFFF.toInt())
        c.paintLine64(tid, 26f, 33f, 36f, 33f, 2.6f, 0xFFFFFFFF.toInt())
        c.paintLine64(tid, 36f, 33f, 29f, 45f, 2.6f, 0xFFFFFFFF.toInt())
        c.paintCircle64(tid, 14f, 52f, 3f, 0xFF34D399.toInt())
        c.paintCircle64(tid, 24f, 52f, 3f, 0xFF22D3EE.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintAutodocRig(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF94A3B8.toInt(), 0xFFC8D4E0.toInt(), 0xFFE2E8F0.toInt(), 3381, period = 8)
        c.clearHeightTile(tid, 0.62f)
        // Cyan surgical scanner bar across top
        c.paintRect64(tid, 6f, 6f, 58f, 16f, 1.0f, 0xFF0F172A.toInt())
        c.paintRect64(tid, 10f, 9f, 54f, 13f, 0.5f, 0xFF22D3EE.toInt())
        // Emerald medical cross
        c.paintRect64(tid, 26f, 26f, 38f, 52f, 1.0f, 0xFF34D399.toInt())
        c.paintRect64(tid, 19f, 33f, 45f, 45f, 1.0f, 0xFF34D399.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintRainFunnel(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF334155.toInt(), 0xFF475569.toInt(), 0xFF64748B.toInt(), 3391, period = 7)
        c.clearHeightTile(tid, 0.56f)
        c.paintCircle64(tid, 32f, 32f, 24f, 0xFF1E293B.toInt())
        c.paintCircle64(tid, 32f, 32f, 19f, 0xFF0EA5E9.toInt())
        c.paintCircle64(tid, 32f, 32f, 11f, 0xFF0369A1.toInt())
        c.paintCircle64(tid, 32f, 32f, 5f, 0xFF0F172A.toInt())
        c.paintLine64(tid, 20f, 22f, 30f, 22f, 1.8f, 0xFFBAE6FD.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF1A2029.toInt())
    }

    private fun paintSmokingRack(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF4E341D.toInt(), 0xFF6F4B2C.toInt(), 0xFF8C6239.toInt(), 3401, period = 7)
        c.clearHeightTile(tid, 0.54f)
        // Crossed slats & hanging strip texture
        for (x in listOf(14f, 28f, 42f, 54f)) {
            c.paintLine64(tid, x, 6f, x, 58f, 2.2f, 0xFF3A2412.toInt())
        }
        for (y in listOf(16f, 32f, 48f)) {
            c.paintLine64(tid, 6f, y, 58f, y, 1.8f, 0xFF94A3B8.toInt())
        }
        c.paintRect64(tid, 16f, 18f, 26f, 44f, 0.8f, 0xFF9A3412.toInt())
        c.paintRect64(tid, 34f, 20f, 44f, 46f, 0.8f, 0xFFB45309.toInt())
        c.paintBevel64(tid, 0xFF8C6239.toInt(), 0xFF281A0E.toInt())
    }

    private fun paintAshDebris(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF22252A.toInt(), 0xFF373C44.toInt(), 0xFF4E5560.toInt(), 3411, period = 5)
        c.clearHeightTile(tid, 0.40f)
        c.paintCircle64(tid, 18f, 24f, 8f, 0xFF1A1D21.toInt())
        c.paintCircle64(tid, 44f, 38f, 10f, 0xFF2A2E35.toInt())
        c.paintCircle64(tid, 30f, 46f, 5f, 0xFF64748B.toInt())
        c.paintLine64(tid, 14f, 18f, 24f, 22f, 1.6f, 0xFF111317.toInt())
        c.paintLine64(tid, 40f, 30f, 52f, 24f, 1.6f, 0xFF111317.toInt())
        c.paintBevel64(tid, 0xFF475569.toInt(), 0xFF111317.toInt())
    }

    private fun paintButcherRack(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF472A18.toInt(), 0xFF6B3E24.toInt(), 0xFF8C5332.toInt(), 3421, period = 7)
        c.clearHeightTile(tid, 0.58f)
        // Heavy timber crossbar & vertical A-frame posts
        c.paintRect64(tid, 8f, 6f, 16f, 58f, 1.0f, 0xFF3A2213.toInt())
        c.paintRect64(tid, 48f, 6f, 56f, 58f, 1.0f, 0xFF3A2213.toInt())
        c.paintRect64(tid, 6f, 12f, 58f, 20f, 1.0f, 0xFF94A3B8.toInt())
        // Steel gambrel hooks & butchered crimson slab accents
        for (hx in listOf(22f, 32f, 42f)) {
            c.paintLine64(tid, hx, 16f, hx, 32f, 2.0f, 0xFFD9E3EE.toInt())
            c.paintCircle64(tid, hx, 34f, 3.2f, 0xFF94A3B8.toInt())
        }
        c.paintRect64(tid, 19f, 34f, 29f, 52f, 0.8f, 0xFF991B1B.toInt())
        c.paintRect64(tid, 36f, 36f, 45f, 50f, 0.8f, 0xFFB91C1C.toInt())
        c.paintBevel64(tid, 0xFF94A3B8.toInt(), 0xFF281A0E.toInt())
    }

    private fun paintRainPuddle(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0x00000000)
        c.clearHeightTile(tid, 0.25f)
        // Translucent organic puddle pool with cel sky reflection
        c.paintCircle64(tid, 28f, 33f, 20f, 0xB8215A78.toInt())
        c.paintCircle64(tid, 40f, 29f, 15f, 0xB8215A78.toInt())
        c.paintCircle64(tid, 24f, 30f, 16f, 0xC83889AD.toInt())
        c.paintCircle64(tid, 38f, 28f, 11f, 0xC83889AD.toInt())
        c.paintLine64(tid, 17f, 25f, 33f, 22f, 2.0f, 0xB8A6E3F7.toInt())
        c.paintLine64(tid, 31f, 34f, 44f, 32f, 1.4f, 0x888EDDF5.toInt())
    }

    private fun paintPorcelainFixture(c: AtlasCanvas, tid: Int, isSink: Boolean) {
        c.fillCelBands(tid, 0xFFA7B8C5.toInt(), 0xFFCFDCE5.toInt(), 0xFFE8F0F5.toInt(), if (isSink) 3871 else 3861, period = 7)
        c.clearHeightTile(tid, 0.56f)
        if (isSink) {
            c.paintRect64(tid, 12f, 14f, 52f, 48f, 4f, 0xFF28303B.toInt())
            c.paintRect64(tid, 15f, 17f, 49f, 45f, 3f, 0xFF3E6F88.toInt())
            c.paintCircle64(tid, 32f, 31f, 4.5f, 0xFF1E293B.toInt())
            c.paintRect64(tid, 28f, 6f, 36f, 18f, 2f, 0xFF94A3B8.toInt())
            c.paintLine64(tid, 18f, 22f, 30f, 20f, 1.6f, 0xFF93D5EE.toInt())
        } else {
            c.paintCircle64(tid, 32f, 34f, 18f, 0xFF28303B.toInt())
            c.paintCircle64(tid, 32f, 34f, 15f, 0xFF537B8E.toInt())
            c.paintCircle64(tid, 32f, 35f, 10f, 0xFF2B4F62.toInt())
            c.paintRect64(tid, 14f, 6f, 50f, 18f, 2f, 0xFFB8C7D3.toInt())
            c.paintRect64(tid, 20f, 9f, 28f, 13f, 1f, 0xFF94A3B8.toInt())
        }
        c.paintBevel64(tid, 0xFFF1F5F9.toInt(), 0xFF475569.toInt())
    }

    private fun paintFuelBarrelSide(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF7F1D1D.toInt(), 0xFFB91C1C.toInt(), 0xFFDC2626.toInt(), 3881, period = 6)
        c.clearHeightTile(tid, 0.52f)
        // Ribbed industrial steel drum bands + amber hazard stripe
        c.paintRect64(tid, 0f, 12f, 64f, 17f, 0f, 0xFF450A0A.toInt())
        c.paintRect64(tid, 0f, 47f, 64f, 52f, 0f, 0xFF450A0A.toInt())
        c.paintRect64(tid, 0f, 25f, 64f, 39f, 0f, 0xFFD97706.toInt())
        c.paintRect64(tid, 0f, 27f, 64f, 36f, 0f, 0xFFF59E0B.toInt())
        // Bold dark hazard chevron
        c.paintLine64(tid, 10f, 37f, 18f, 26f, 2.4f, 0xFF1F242B.toInt())
        c.paintLine64(tid, 28f, 37f, 36f, 26f, 2.4f, 0xFF1F242B.toInt())
        c.paintLine64(tid, 46f, 37f, 54f, 26f, 2.4f, 0xFF1F242B.toInt())
        c.paintBevel64(tid, 0xFFEF4444.toInt(), 0xFF350808.toInt())
    }

    private fun paintFuelBarrelTop(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF6B1515.toInt(), 0xFF991B1B.toInt(), 0xFFC22727.toInt(), 3891, period = 6)
        c.clearHeightTile(tid, 0.58f)
        c.paintCircle64(tid, 32f, 32f, 24f, 0xFF450A0A.toInt())
        c.paintCircle64(tid, 32f, 32f, 21f, 0xFF991B1B.toInt())
        // Brass bung cap + vent plug
        c.paintCircle64(tid, 22f, 24f, 6f, 0xFF282F38.toInt())
        c.paintCircle64(tid, 22f, 24f, 4.2f, 0xFFD4A64A.toInt())
        c.paintCircle64(tid, 42f, 39f, 4f, 0xFF282F38.toInt())
        c.paintCircle64(tid, 42f, 39f, 2.6f, 0xFF94A3B8.toInt())
        c.paintBevel64(tid, 0xFFDC2626.toInt(), 0xFF2A0808.toInt())
    }

    private fun paintGasPumpFront(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF8C1D1D.toInt(), 0xFFC82D2D.toInt(), 0xFFE14B4B.toInt(), 3901, period = 7)
        c.clearHeightTile(tid, 0.55f)
        // Weathered cream dial window & meter numerals
        c.paintRect64(tid, 10f, 10f, 54f, 32f, 3f, 0xFF282F38.toInt())
        c.paintRect64(tid, 13f, 13f, 51f, 29f, 2f, 0xFFEFE6CE.toInt())
        c.paintRect64(tid, 16f, 16f, 48f, 21f, 1f, 0xFF1E293B.toInt())
        c.paintLine64(tid, 19f, 18.5f, 39f, 18.5f, 1.5f, 0xFFF59E0B.toInt())
        // Station cream waist band + nozzle slot
        c.paintRect64(tid, 6f, 38f, 58f, 48f, 1f, 0xFFE8DCC2.toInt())
        c.paintRect64(tid, 24f, 50f, 40f, 58f, 2f, 0xFF1F242B.toInt())
        c.paintBevel64(tid, 0xFFFCA5A5.toInt(), 0xFF3A0B0B.toInt())
    }

    private fun paintBloodDecal(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0x00000000)
        c.clearHeightTile(tid, 0.5f)
        // Multi-lobed dark crimson splatter overlay with transparent edges
        c.paintCircle64(tid, 32f, 32f, 15f, 0xE66F1016.toInt())
        c.paintCircle64(tid, 20f, 25f, 9f, 0xE66F1016.toInt())
        c.paintCircle64(tid, 44f, 38f, 8f, 0xE66F1016.toInt())
        c.paintCircle64(tid, 28f, 45f, 7f, 0xDC7A141A.toInt())
        c.paintCircle64(tid, 42f, 20f, 5.5f, 0xCC7A141A.toInt())
        c.paintCircle64(tid, 13f, 38f, 3.8f, 0xCC8A181F.toInt())
        c.paintCircle64(tid, 51f, 28f, 3.2f, 0xCC8A181F.toInt())
        // Deeper coagulated pool core + wet specular glint
        c.paintCircle64(tid, 31f, 31f, 9.5f, 0xF04A070B.toInt())
        c.paintLine64(tid, 24f, 27f, 33f, 25f, 1.4f, 0xCCBF2A32.toInt())
    }

    private fun paintBrassCasingDecal(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0x00000000)
        c.clearHeightTile(tid, 0.5f)
        // Scattered gleaming brass spent shell casings with dark ink silhouettes
        val shells = arrayOf(
            floatArrayOf(14f, 22f, 26f, 26f),
            floatArrayOf(34f, 18f, 46f, 14f),
            floatArrayOf(28f, 38f, 42f, 39f),
            floatArrayOf(18f, 44f, 27f, 51f),
            floatArrayOf(42f, 44f, 52f, 38f),
        )
        for (s in shells) {
            c.paintLine64(tid, s[0], s[1], s[2], s[3], 4.0f, 0xFF282F38.toInt())
            c.paintLine64(tid, s[0], s[1], s[2], s[3], 2.5f, 0xFFC89E44.toInt())
            c.paintLine64(tid, s[0], s[1] - 0.8f, (s[0] + s[2]) * 0.5f, (s[1] + s[3]) * 0.5f - 0.8f, 1.0f, 0xFFF2D680.toInt())
        }
    }

    private fun paintWoodFurnitureDark(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF472E1B.toInt(), 0xFF634128.toInt(), 0xFF7D5436.toInt(), 3931, period = 6)
        c.clearHeightTile(tid, 0.52f)
        for (y in listOf(16f, 32f, 48f)) {
            c.paintLine64(tid, 0f, y, 63f, y, 1.2f, 0xFF331F12.toInt())
        }
        c.paintBevel64(tid, 0xFF9E6E4A.toInt(), 0xFF26160C.toInt())
    }

    private fun paintSofaFabric(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF3B4A58.toInt(), 0xFF4E6274.toInt(), 0xFF647B90.toInt(), 3941, period = 5)
        c.clearHeightTile(tid, 0.56f)
        // Subtle woven cushion seam lines & button tufts
        c.paintLine64(tid, 32f, 4f, 32f, 60f, 1.5f, 0xFF293540.toInt())
        c.paintLine64(tid, 4f, 32f, 60f, 32f, 1.2f, 0xFF293540.toInt())
        for (cx in listOf(16f, 48f)) {
            c.paintCircle64(tid, cx, 18f, 2.2f, 0xFF293540.toInt())
            c.paintCircle64(tid, cx, 46f, 2.2f, 0xFF293540.toInt())
        }
        c.paintBevel64(tid, 0xFF839BB0.toInt(), 0xFF222D38.toInt())
    }

    private fun paintBedQuilt(c: AtlasCanvas, tid: Int) {
        // Seamless warm quilted blanket tile so 1x2 and 2x2 beds join cleanly without double stripes
        c.fillCelBands(tid, 0xFF6B3632.toInt(), 0xFF8C4C46.toInt(), 0xFFA8625B.toInt(), 3951, period = 8)
        c.clearHeightTile(tid, 0.54f)
        for (i in listOf(0f, 32f)) {
            c.paintLine64(tid, i, 0f, i, 64f, 1.4f, 0xFF532824.toInt())
            c.paintLine64(tid, 0f, i, 64f, i, 1.4f, 0xFF532824.toInt())
        }
        // Subtle diamond quilting stitch pattern
        c.paintLine64(tid, 0f, 32f, 32f, 0f, 1.0f, 0xFF5B2D28.toInt())
        c.paintLine64(tid, 32f, 0f, 64f, 32f, 1.0f, 0xFF5B2D28.toInt())
        c.paintLine64(tid, 0f, 32f, 32f, 64f, 1.0f, 0xFF5B2D28.toInt())
        c.paintLine64(tid, 32f, 64f, 64f, 32f, 1.0f, 0xFF5B2D28.toInt())
    }

    private fun paintBedPillow(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFFD9D3C5.toInt(), 0xFFEAE4D8.toInt(), 0xFFF7F3EA.toInt(), 3961, period = 7)
        c.clearHeightTile(tid, 0.58f)
        c.paintRect64(tid, 5f, 5f, 59f, 59f, 4f, 0xFFF1ECE1.toInt())
        c.paintLine64(tid, 12f, 24f, 52f, 24f, 1.0f, 0xFFC5BCAE.toInt())
        c.paintLine64(tid, 16f, 40f, 48f, 40f, 1.0f, 0xFFC5BCAE.toInt())
        c.paintBevel64(tid, 0xFFFFFFFF.toInt(), 0xFFA39B8D.toInt())
    }

    private fun paintCounterTop(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFFAFA99E.toInt(), 0xFFC7C2B7.toInt(), 0xFFDDD8CE.toInt(), 3971, period = 5)
        c.clearHeightTile(tid, 0.62f)
        // Subtle speckled laminate flecks
        for (i in 0 until 22) {
            val px = ((i * 37 + 11) % 56 + 4).toFloat()
            val py = ((i * 53 + 7) % 56 + 4).toFloat()
            c.paintCircle64(tid, px, py, 1.3f, if (i % 2 == 0) 0xFF8A857C.toInt() else 0xFFEAE6DE.toInt())
        }
        c.paintBevel64(tid, 0xFFF4F1EA.toInt(), 0xFF6B665D.toInt())
    }

    private fun paintCounterCabinet(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF5D4632.toInt(), 0xFF7A5D44.toInt(), 0xFF947355.toInt(), 3981, period = 7)
        c.clearHeightTile(tid, 0.54f)
        // Twin recessed cabinet doors & brass knobs
        c.paintRect64(tid, 5f, 8f, 29f, 56f, 2f, 0xFF6B513B.toInt())
        c.paintRect64(tid, 35f, 8f, 59f, 56f, 2f, 0xFF6B513B.toInt())
        c.paintRect64(tid, 8f, 12f, 26f, 52f, 1f, 0xFF7F6248.toInt())
        c.paintRect64(tid, 38f, 12f, 56f, 52f, 1f, 0xFF7F6248.toInt())
        c.paintCircle64(tid, 24f, 30f, 2.3f, 0xFFD4A64A.toInt())
        c.paintCircle64(tid, 40f, 30f, 2.3f, 0xFFD4A64A.toInt())
        c.paintBevel64(tid, 0xFFB08C68.toInt(), 0xFF2E2115.toInt())
    }

    private fun paintDresserFront(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF472F1C.toInt(), 0xFF634229.toInt(), 0xFF7E5537.toInt(), 3991, period = 6)
        c.clearHeightTile(tid, 0.54f)
        // Three stacked drawers with antique brass pulls
        for (i in 0 until 3) {
            val y0 = 6f + i * 18f
            val y1 = y0 + 15f
            c.paintRect64(tid, 5f, y0, 59f, y1, 2f, 0xFF724D30.toInt())
            c.paintLine64(tid, 5f, y1, 59f, y1, 1.5f, 0xFF2B1B0F.toInt())
            c.paintRect64(tid, 24f, y0 + 6f, 40f, y0 + 9f, 0f, 0xFFD4A64A.toInt())
        }
        c.paintBevel64(tid, 0xFFA3744F.toInt(), 0xFF26160C.toInt())
    }

    private fun paintBathtubPorcelain(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFFC5D5DC.toInt(), 0xFFDCE7EC.toInt(), 0xFFF0F6F9.toInt(), 4001, period = 7)
        c.clearHeightTile(tid, 0.66f)
        // Recessed enameled basin sheen & chrome drain
        c.paintRect64(tid, 8f, 8f, 56f, 56f, 4f, 0xFFB8C9D1.toInt())
        c.paintRect64(tid, 12f, 12f, 52f, 52f, 3f, 0xFFD1DFE5.toInt())
        c.paintCircle64(tid, 32f, 19f, 3.2f, 0xFF5D6A75.toInt())
        c.paintCircle64(tid, 32f, 19f, 1.8f, 0xFF282F38.toInt())
        c.paintBevel64(tid, 0xFFFFFFFF.toInt(), 0xFF788B96.toInt())
    }

    private fun paintDeskTop(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFF543C29.toInt(), 0xFF6E513A.toInt(), 0xFF886548.toInt(), 4011, period = 6)
        c.clearHeightTile(tid, 0.56f)
        // Dark green leather blotter pad & paper sheet stack
        c.paintRect64(tid, 14f, 14f, 50f, 50f, 1.5f, 0xFF2E4D3E.toInt())
        c.paintRect64(tid, 22f, 20f, 40f, 44f, 0f, 0xFFEAE3D2.toInt())
        c.paintLine64(tid, 25f, 26f, 37f, 26f, 1.0f, 0xFF64748B.toInt())
        c.paintLine64(tid, 25f, 31f, 37f, 31f, 1.0f, 0xFF64748B.toInt())
        c.paintLine64(tid, 25f, 36f, 34f, 36f, 1.0f, 0xFF64748B.toInt())
        c.paintBevel64(tid, 0xFFAA8260.toInt(), 0xFF2D1E13.toInt())
    }

    private fun paintCeilingLampGlow(c: AtlasCanvas, tid: Int) {
        c.fillCelBands(tid, 0xFFD99E44.toInt(), 0xFFF7D47A.toInt(), 0xFFFFF2C4.toInt(), 4021, period = 5)
        c.clearHeightTile(tid, 0.48f)
        // Warm brushed-brass bezel rim & glowing milk-glass dome
        c.paintCircle64(tid, 32f, 32f, 25f, 0xFF6B4F24.toInt())
        c.paintCircle64(tid, 32f, 32f, 21f, 0xFFFFE59E.toInt())
        c.paintCircle64(tid, 32f, 32f, 14f, 0xFFFFF7D9.toInt())
        c.paintBevel64(tid, 0xFFFFFBEB.toInt(), 0xFF5A401B.toInt())
    }
}
