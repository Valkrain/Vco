package com.example.game.render

import com.example.game.core.BlockDef
import com.example.game.core.BlockOrientation
import com.example.game.core.CddaTileId
import com.example.game.core.RenderStyle
import com.example.game.core.TileId
import com.example.game.core.WorldGrid

/**
 * Custom 3D voxel geometry emitters for placed Cataclysm machines, workstations,
 * terminals, and fixtures. All meshes reuse the existing cel-shaded procedural atlas
 * tiles for consistent artistic style across held, dropped, and placed variants.
 */
internal object VoxelCddaMachineMeshers {

    fun emit(
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        def: BlockDef,
        sink: VoxelMesher.QuadSink,
    ) {
        val facing = BlockOrientation.facingFromState(world.getBlockState(wx, wy, wz))
        when (def.renderStyle) {
            RenderStyle.TERMINAL -> emitTerminal(wx, wy, wz, facing, def, sink)
            RenderStyle.CURTAIN_WINDOW -> emitCurtainWindow(wx, wy, wz, facing, def, sink)
            RenderStyle.SOLAR_PANEL -> emitSolarPanel(wx, wy, wz, facing, def, sink)
            RenderStyle.BATTERY_BANK -> emitBatteryBank(wx, wy, wz, facing, def, sink)
            RenderStyle.FUEL_GENERATOR -> emitFuelGenerator(wx, wy, wz, facing, def, sink)
            RenderStyle.WORKLIGHT -> emitWorklight(wx, wy, wz, facing, def, sink)
            RenderStyle.MINIFRIDGE -> emitMinifridge(wx, wy, wz, facing, def, sink)
            RenderStyle.CHARGING_STATION -> emitChargingStation(wx, wy, wz, facing, def, sink)
            RenderStyle.AUTODOC_RIG -> emitAutodocRig(wx, wy, wz, facing, def, sink)
            RenderStyle.RAIN_FUNNEL -> emitRainFunnel(wx, wy, wz, def, sink)
            RenderStyle.SMOKING_RACK -> emitSmokingRack(wx, wy, wz, facing, def, sink)
            RenderStyle.BUTCHER_RACK -> emitButcherRack(wx, wy, wz, facing, def, sink)
            RenderStyle.GRID_CONTROL -> emitGridControl(wx, wy, wz, facing, def, sink)
            RenderStyle.RAIN_PUDDLE -> emitRainPuddle(wx, wy, wz, sink)
            RenderStyle.TOILET -> emitToilet(wx, wy, wz, facing, sink)
            RenderStyle.SINK -> emitSink(wx, wy, wz, facing, sink)
            RenderStyle.FUEL_BARREL -> emitFuelBarrel(wx, wy, wz, sink)
            RenderStyle.GAS_PUMP -> emitGasPump(wx, wy, wz, facing, sink)
            else -> Unit
        }
    }

    private fun box(
        sink: VoxelMesher.QuadSink,
        wx: Int, wy: Int, wz: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        top: Int, side: Int, bottom: Int = side, front: Int = side,
        emissive: Float = 0f,
        facing: Int = BlockOrientation.FACING_SOUTH,
        fullUv: Boolean = true,
    ) {
        VoxelShapeMeshers.emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = x0, y0 = y0, z0 = z0,
            x1 = x1, y1 = y1, z1 = z1,
            topTile = top, sideTile = side, bottomTile = bottom, frontTile = front,
            emissive = emissive,
            fullFaceUv = fullUv,
            facing = facing,
        )
    }

    /** Desk pedestal + recessed CRT phosphor screen + angled keyboard shelf. */
    private fun emitTerminal(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val steel = CddaTileId.CORRUGATED_STEEL
        val frame = CddaTileId.REINFORCED_FRAME
        // Heavy cabinet base
        box(sink, wx, wy, wz, 0.08f, 0.0f, 0.14f, 0.92f, 0.42f, 0.84f, steel, steel, frame, steel, 0f, facing)
        // Angled keyboard deck protruding toward player
        box(sink, wx, wy, wz, 0.12f, 0.42f, 0.48f, 0.88f, 0.50f, 0.90f, TileId.SWATCH_STONE, frame, frame, frame, 0f, facing)
        // CRT monitor housing
        box(sink, wx, wy, wz, 0.14f, 0.42f, 0.14f, 0.86f, 0.96f, 0.66f, steel, steel, frame, CddaTileId.COMPUTER_TERMINAL, 0.0f, facing)
        // Emissive phosphor screen insert
        box(sink, wx, wy, wz, 0.22f, 0.52f, 0.65f, 0.78f, 0.88f, 0.68f, TileId.SWATCH_GLOW_GREEN, CddaTileId.COMPUTER_TERMINAL, frame, CddaTileId.COMPUTER_TERMINAL, def.emissive, facing)
        // Status strip on cabinet front
        box(sink, wx, wy, wz, 0.60f, 0.26f, 0.83f, 0.82f, 0.34f, 0.86f, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, frame, TileId.SWATCH_GLOW_GREEN, 0.45f, facing)
    }

    /** Wooden window frame with recessed sill and drawn pleated cloth curtains. */
    private fun emitCurtainWindow(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val wood = CddaTileId.BENCH_WOOD
        val curtain = CddaTileId.CURTAIN_WINDOW
        // Outer perimeter frame
        box(sink, wx, wy, wz, 0.0f, 0.0f, 0.34f, 1.0f, 0.10f, 0.72f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.0f, 0.90f, 0.34f, 1.0f, 1.0f, 0.72f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.0f, 0.10f, 0.36f, 0.10f, 0.90f, 0.64f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.90f, 0.10f, 0.36f, 1.0f, 0.90f, 0.64f, wood, wood, wood, wood, 0f, facing)
        // Curtain rod across top
        box(sink, wx, wy, wz, 0.04f, 0.86f, 0.64f, 0.96f, 0.92f, 0.72f, CddaTileId.REINFORCED_FRAME, CddaTileId.REINFORCED_FRAME, CddaTileId.REINFORCED_FRAME, CddaTileId.REINFORCED_FRAME, 0f, facing)
        // Pleated left & right curtain panels meeting at center seam
        box(sink, wx, wy, wz, 0.09f, 0.10f, 0.44f, 0.49f, 0.88f, 0.62f, curtain, curtain, curtain, curtain, 0f, facing)
        box(sink, wx, wy, wz, 0.51f, 0.10f, 0.45f, 0.91f, 0.88f, 0.63f, curtain, curtain, curtain, curtain, 0f, facing)
        // Center pleat depth rib
        box(sink, wx, wy, wz, 0.24f, 0.10f, 0.61f, 0.32f, 0.86f, 0.66f, curtain, curtain, curtain, curtain, 0f, facing)
        box(sink, wx, wy, wz, 0.68f, 0.10f, 0.62f, 0.76f, 0.86f, 0.67f, curtain, curtain, curtain, curtain, 0f, facing)
    }

    /** Aluminum pedestal base + twin support struts + stepped angled photovoltaic wing. */
    private fun emitSolarPanel(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val steel = CddaTileId.CORRUGATED_STEEL
        val frame = CddaTileId.REINFORCED_FRAME
        val pv = CddaTileId.SOLAR_PANEL
        // Base pad & angled legs
        box(sink, wx, wy, wz, 0.20f, 0.0f, 0.20f, 0.80f, 0.08f, 0.80f, steel, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.42f, 0.08f, 0.34f, 0.58f, 0.46f, 0.50f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.26f, 0.08f, 0.60f, 0.36f, 0.34f, 0.70f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.64f, 0.08f, 0.60f, 0.74f, 0.34f, 0.70f, frame, frame, frame, frame, 0f, facing)
        // Stepped solar deck tilted upward toward -Z
        box(sink, wx, wy, wz, 0.04f, 0.42f, 0.08f, 0.96f, 0.52f, 0.38f, pv, frame, frame, frame, 0.08f, facing)
        box(sink, wx, wy, wz, 0.04f, 0.34f, 0.36f, 0.96f, 0.44f, 0.66f, pv, frame, frame, frame, 0.08f, facing)
        box(sink, wx, wy, wz, 0.04f, 0.26f, 0.64f, 0.96f, 0.36f, 0.92f, pv, frame, frame, frame, 0.08f, facing)
    }

    /** Heavy battery rack with twin armored cells, brass terminals, and charge bar strip. */
    private fun emitBatteryBank(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val steel = CddaTileId.CORRUGATED_STEEL
        val bat = CddaTileId.BATTERY_BANK
        // Steel skid base
        box(sink, wx, wy, wz, 0.06f, 0.0f, 0.10f, 0.94f, 0.10f, 0.90f, frame, frame, frame, frame, 0f, facing)
        // Twin upright battery modules
        box(sink, wx, wy, wz, 0.10f, 0.10f, 0.14f, 0.47f, 0.76f, 0.86f, steel, bat, frame, bat, 0f, facing)
        box(sink, wx, wy, wz, 0.53f, 0.10f, 0.14f, 0.90f, 0.76f, 0.86f, steel, bat, frame, bat, 0f, facing)
        // Top busbars & terminal posts
        box(sink, wx, wy, wz, 0.20f, 0.76f, 0.40f, 0.36f, 0.86f, 0.56f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, frame, TileId.SWATCH_GOLD, 0f, facing)
        box(sink, wx, wy, wz, 0.64f, 0.76f, 0.40f, 0.80f, 0.86f, 0.56f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, frame, TileId.SWATCH_GOLD, 0f, facing)
        // Cyan charge indicator bar
        box(sink, wx, wy, wz, 0.16f, 0.54f, 0.85f, 0.84f, 0.64f, 0.89f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, frame, TileId.SWATCH_DIAMOND, 0.42f, facing)
    }

    /** Tubular roll-cage generator with engine block, top fuel tank, and vertical exhaust pipe. */
    private fun emitFuelGenerator(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val gen = CddaTileId.FUEL_GENERATOR
        val steel = CddaTileId.CORRUGATED_STEEL
        // Skid base
        box(sink, wx, wy, wz, 0.06f, 0.0f, 0.08f, 0.94f, 0.08f, 0.92f, frame, frame, frame, frame, 0f, facing)
        // Four corner roll-cage uprights
        box(sink, wx, wy, wz, 0.06f, 0.08f, 0.08f, 0.14f, 0.76f, 0.16f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.86f, 0.08f, 0.08f, 0.94f, 0.76f, 0.16f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.06f, 0.08f, 0.84f, 0.14f, 0.76f, 0.92f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.86f, 0.08f, 0.84f, 0.94f, 0.76f, 0.92f, frame, frame, frame, frame, 0f, facing)
        // Top frame rails
        box(sink, wx, wy, wz, 0.06f, 0.70f, 0.08f, 0.94f, 0.78f, 0.16f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.06f, 0.70f, 0.84f, 0.94f, 0.78f, 0.92f, frame, frame, frame, frame, 0f, facing)
        // Main orange engine body
        box(sink, wx, wy, wz, 0.14f, 0.08f, 0.18f, 0.86f, 0.54f, 0.82f, gen, gen, frame, gen, 0f, facing)
        // Upper fuel tank
        box(sink, wx, wy, wz, 0.18f, 0.54f, 0.22f, 0.70f, 0.74f, 0.78f, gen, steel, frame, steel, 0f, facing)
        // Vertical exhaust muffler
        box(sink, wx, wy, wz, 0.72f, 0.54f, 0.24f, 0.86f, 0.98f, 0.38f, frame, steel, frame, steel, 0f, facing)
    }

    /** Tripod-mounted industrial floodlight with bright emissive lamp head. */
    private fun emitWorklight(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val lamp = CddaTileId.POWERED_WORKLIGHT
        // Tripod feet
        box(sink, wx, wy, wz, 0.18f, 0.0f, 0.18f, 0.32f, 0.08f, 0.32f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.68f, 0.0f, 0.18f, 0.82f, 0.08f, 0.32f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.43f, 0.0f, 0.72f, 0.57f, 0.08f, 0.86f, frame, frame, frame, frame, 0f, facing)
        // Center pole
        box(sink, wx, wy, wz, 0.45f, 0.06f, 0.45f, 0.55f, 0.68f, 0.55f, frame, frame, frame, frame, 0f, facing)
        // Yoke bracket
        box(sink, wx, wy, wz, 0.22f, 0.64f, 0.44f, 0.78f, 0.72f, 0.56f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, frame, TileId.SWATCH_GOLD, 0f, facing)
        // Lamp housing + glowing reflector lens
        box(sink, wx, wy, wz, 0.20f, 0.66f, 0.30f, 0.80f, 0.98f, 0.64f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.26f, 0.72f, 0.63f, 0.74f, 0.92f, 0.69f, lamp, lamp, lamp, lamp, def.emissive, facing)
    }

    /** Compact insulated white/slate mini-fridge with recessed handle and top cooling vent. */
    private fun emitMinifridge(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val body = CddaTileId.CORRUGATED_STEEL
        val front = CddaTileId.POWERED_MINIFRIDGE
        val frame = CddaTileId.REINFORCED_FRAME
        // Four short rubber feet
        box(sink, wx, wy, wz, 0.14f, 0.0f, 0.16f, 0.26f, 0.06f, 0.28f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.74f, 0.0f, 0.16f, 0.86f, 0.06f, 0.28f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.14f, 0.0f, 0.72f, 0.26f, 0.06f, 0.84f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.74f, 0.0f, 0.72f, 0.86f, 0.06f, 0.84f, frame, frame, frame, frame, 0f, facing)
        // Main cabinet
        box(sink, wx, wy, wz, 0.12f, 0.06f, 0.14f, 0.88f, 0.88f, 0.84f, body, body, frame, front, 0f, facing)
        // Top vent bezel
        box(sink, wx, wy, wz, 0.20f, 0.88f, 0.20f, 0.80f, 0.94f, 0.78f, frame, frame, body, frame, 0f, facing)
        // Vertical door handle bar
        box(sink, wx, wy, wz, 0.72f, 0.34f, 0.84f, 0.79f, 0.74f, 0.90f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, frame, TileId.SWATCH_DIAMOND, 0.18f, facing)
    }

    /** Sloped dock console with upright charging cradles and glowing cyan dock strip. */
    private fun emitChargingStation(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val steel = CddaTileId.CORRUGATED_STEEL
        val chg = CddaTileId.CHARGING_STATION
        // Pedestal
        box(sink, wx, wy, wz, 0.14f, 0.0f, 0.18f, 0.86f, 0.56f, 0.82f, steel, chg, frame, chg, 0f, facing)
        // Upright rear backboard
        box(sink, wx, wy, wz, 0.16f, 0.56f, 0.18f, 0.84f, 0.94f, 0.40f, frame, steel, frame, chg, 0.15f, facing)
        // Slanted dock tray & glowing slot bar
        box(sink, wx, wy, wz, 0.20f, 0.56f, 0.44f, 0.80f, 0.64f, 0.80f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.24f, 0.64f, 0.50f, 0.76f, 0.70f, 0.68f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, frame, TileId.SWATCH_DIAMOND, def.emissive, facing)
    }

    /** Medical autodoc surgical station: plinth base, articulated overhead arm, and vitals monitor. */
    private fun emitAutodocRig(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val steel = CddaTileId.CORRUGATED_STEEL
        val doc = CddaTileId.AUTODOC_RIG
        // Base platform
        box(sink, wx, wy, wz, 0.06f, 0.0f, 0.08f, 0.94f, 0.18f, 0.92f, frame, steel, frame, doc, 0f, facing)
        // Rear medical column
        box(sink, wx, wy, wz, 0.18f, 0.18f, 0.10f, 0.82f, 0.94f, 0.40f, steel, doc, frame, doc, 0f, facing)
        // Overhead surgical arm cantilever
        box(sink, wx, wy, wz, 0.36f, 0.82f, 0.40f, 0.64f, 0.94f, 0.86f, steel, frame, frame, frame, 0f, facing)
        // Emissive scanner emitter under arm
        box(sink, wx, wy, wz, 0.38f, 0.74f, 0.62f, 0.62f, 0.82f, 0.84f, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, def.emissive, facing)
        // Side vitals screen
        box(sink, wx, wy, wz, 0.24f, 0.48f, 0.39f, 0.76f, 0.74f, 0.44f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, frame, TileId.SWATCH_DIAMOND, 0.45f, facing)
    }

    /** Tiered sheet-metal catch funnel over a cylindrical support drum. */
    private fun emitRainFunnel(wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val steel = CddaTileId.CORRUGATED_STEEL
        val frame = CddaTileId.REINFORCED_FRAME
        val top = CddaTileId.RAIN_FUNNEL
        // Support stand legs & base drum
        box(sink, wx, wy, wz, 0.24f, 0.0f, 0.24f, 0.76f, 0.34f, 0.76f, steel, frame, frame, frame)
        // Mid cone tier
        box(sink, wx, wy, wz, 0.14f, 0.34f, 0.14f, 0.86f, 0.56f, 0.86f, steel, steel, frame, steel)
        // Wide flared catch rim
        box(sink, wx, wy, wz, 0.04f, 0.56f, 0.04f, 0.96f, 0.76f, 0.96f, top, steel, frame, steel)
        // Recessed water pool swatch inside top rim
        box(sink, wx, wy, wz, 0.16f, 0.74f, 0.16f, 0.84f, 0.78f, 0.84f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, steel, TileId.SWATCH_DIAMOND)
    }

    /** Open A-frame timber rack with twin smoke crossbars and hanging cured strips. */
    private fun emitSmokingRack(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val wood = CddaTileId.BENCH_WOOD
        val rack = CddaTileId.SMOKING_RACK
        // Four corner wooden uprights
        box(sink, wx, wy, wz, 0.10f, 0.0f, 0.16f, 0.20f, 0.94f, 0.26f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.80f, 0.0f, 0.16f, 0.90f, 0.94f, 0.26f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.10f, 0.0f, 0.74f, 0.20f, 0.94f, 0.84f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.80f, 0.0f, 0.74f, 0.90f, 0.94f, 0.84f, wood, wood, wood, wood, 0f, facing)
        // Slatted drying tiers
        box(sink, wx, wy, wz, 0.10f, 0.44f, 0.16f, 0.90f, 0.50f, 0.84f, rack, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.10f, 0.82f, 0.16f, 0.90f, 0.88f, 0.84f, rack, wood, wood, wood, 0f, facing)
    }

    /** Sturdy wooden gantry with steel crossbar and hanging iron meat hooks. */
    private fun emitButcherRack(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val wood = CddaTileId.BENCH_WOOD
        val iron = CddaTileId.REINFORCED_FRAME
        // Heavy feet
        box(sink, wx, wy, wz, 0.08f, 0.0f, 0.18f, 0.24f, 0.08f, 0.82f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.76f, 0.0f, 0.18f, 0.92f, 0.08f, 0.82f, wood, wood, wood, wood, 0f, facing)
        // Upright posts
        box(sink, wx, wy, wz, 0.11f, 0.08f, 0.44f, 0.21f, 0.96f, 0.56f, wood, wood, wood, wood, 0f, facing)
        box(sink, wx, wy, wz, 0.79f, 0.08f, 0.44f, 0.89f, 0.96f, 0.56f, wood, wood, wood, wood, 0f, facing)
        // Top steel gantry beam
        box(sink, wx, wy, wz, 0.08f, 0.88f, 0.42f, 0.92f, 0.98f, 0.58f, iron, iron, iron, iron, 0f, facing)
        // Three iron hooks hanging beneath beam
        box(sink, wx, wy, wz, 0.29f, 0.62f, 0.47f, 0.35f, 0.88f, 0.53f, iron, iron, iron, iron, 0f, facing)
        box(sink, wx, wy, wz, 0.47f, 0.56f, 0.47f, 0.53f, 0.88f, 0.53f, iron, iron, iron, iron, 0f, facing)
        box(sink, wx, wy, wz, 0.65f, 0.62f, 0.47f, 0.71f, 0.88f, 0.53f, iron, iron, iron, iron, 0f, facing)
    }

    /** Compact cel-shaded control boxes for Master Switch, Darkness Sensor, Motion Sensor, and Timer Relay. */
    private fun emitGridControl(wx: Int, wy: Int, wz: Int, facing: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val frame = CddaTileId.REINFORCED_FRAME
        val steel = CddaTileId.CORRUGATED_STEEL
        val accentTile = when (def.id) {
            com.example.game.core.BlockId.MASTER_SWITCH -> TileId.SWATCH_DIAMOND
            com.example.game.core.BlockId.DARKNESS_SENSOR -> TileId.SWATCH_TIDE
            com.example.game.core.BlockId.MOTION_SENSOR -> TileId.SWATCH_GOLD
            else -> TileId.SWATCH_GLOW_GREEN
        }
        // Mounting plinth + sealed housing
        box(sink, wx, wy, wz, 0.24f, 0.0f, 0.24f, 0.76f, 0.12f, 0.76f, frame, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.28f, 0.12f, 0.30f, 0.72f, 0.66f, 0.70f, steel, steel, frame, steel, 0f, facing)
        when (def.id) {
            com.example.game.core.BlockId.MASTER_SWITCH -> {
                // Heavy recessed lever handle + glowing breaker bar
                box(sink, wx, wy, wz, 0.42f, 0.32f, 0.69f, 0.58f, 0.56f, 0.80f, accentTile, accentTile, frame, accentTile, 0.42f, facing)
                box(sink, wx, wy, wz, 0.34f, 0.20f, 0.69f, 0.66f, 0.26f, 0.73f, TileId.SWATCH_FIRE, TileId.SWATCH_FIRE, frame, TileId.SWATCH_FIRE, 0.28f, facing)
            }
            com.example.game.core.BlockId.DARKNESS_SENSOR -> {
                // Top optical photodiode dome + side shroud
                box(sink, wx, wy, wz, 0.34f, 0.66f, 0.36f, 0.66f, 0.82f, 0.64f, accentTile, accentTile, frame, accentTile, 0.38f, facing)
                box(sink, wx, wy, wz, 0.44f, 0.82f, 0.44f, 0.56f, 0.90f, 0.56f, TileId.SWATCH_WHITE, accentTile, frame, accentTile, 0.50f, facing)
            }
            com.example.game.core.BlockId.MOTION_SENSOR -> {
                // Angled amber lens hood + indicator LED
                box(sink, wx, wy, wz, 0.34f, 0.36f, 0.68f, 0.66f, 0.58f, 0.78f, accentTile, accentTile, frame, accentTile, 0.48f, facing)
                box(sink, wx, wy, wz, 0.46f, 0.66f, 0.46f, 0.54f, 0.86f, 0.54f, frame, frame, frame, frame, 0f, facing)
            }
            else -> {
                // Timer Relay dual dial face + emerald pulse strip
                box(sink, wx, wy, wz, 0.34f, 0.30f, 0.68f, 0.66f, 0.58f, 0.74f, accentTile, accentTile, frame, accentTile, 0.42f, facing)
                box(sink, wx, wy, wz, 0.40f, 0.66f, 0.40f, 0.60f, 0.76f, 0.60f, steel, frame, frame, frame, 0f, facing)
            }
        }
    }

    /** Ultra-thin shimmering rainwater puddle film lying just above supporting ground. */
    private fun emitRainPuddle(wx: Int, wy: Int, wz: Int, sink: VoxelMesher.QuadSink) {
        val puddle = CddaTileId.RAIN_PUDDLE
        box(sink, wx, wy, wz, 0.04f, 0.0f, 0.04f, 0.96f, 0.025f, 0.96f, puddle, puddle, puddle, puddle)
    }

    /** Porcelain bathroom toilet with pedestal base, oval bowl rim, and raised cistern tank. */
    private fun emitToilet(wx: Int, wy: Int, wz: Int, facing: Int, sink: VoxelMesher.QuadSink) {
        val pTop = CddaTileId.TOILET_PORCELAIN
        val pSide = CddaTileId.TOILET_PORCELAIN
        val steel = CddaTileId.REINFORCED_FRAME
        // Pedestal base + bowl
        box(sink, wx, wy, wz, 0.30f, 0.0f, 0.24f, 0.70f, 0.22f, 0.62f, pTop, pSide, pSide, pSide, 0f, facing)
        box(sink, wx, wy, wz, 0.22f, 0.22f, 0.16f, 0.78f, 0.44f, 0.66f, pTop, pSide, pSide, pSide, 0f, facing)
        // Rear cistern tank + lid + flush handle
        box(sink, wx, wy, wz, 0.20f, 0.40f, 0.66f, 0.80f, 0.86f, 0.94f, pTop, pSide, pSide, pSide, 0f, facing)
        box(sink, wx, wy, wz, 0.18f, 0.86f, 0.64f, 0.82f, 0.92f, 0.96f, pTop, pSide, pSide, pSide, 0f, facing)
        box(sink, wx, wy, wz, 0.16f, 0.76f, 0.72f, 0.24f, 0.80f, 0.78f, steel, steel, steel, steel, 0f, facing)
    }

    /** Pedestal porcelain sink with recessed basin and arched chrome faucet spout. */
    private fun emitSink(wx: Int, wy: Int, wz: Int, facing: Int, sink: VoxelMesher.QuadSink) {
        val pTop = CddaTileId.SINK_PORCELAIN
        val pSide = CddaTileId.TOILET_PORCELAIN
        val steel = CddaTileId.CORRUGATED_STEEL
        // Pedestal column + counter basin
        box(sink, wx, wy, wz, 0.36f, 0.0f, 0.42f, 0.64f, 0.58f, 0.78f, pSide, pSide, pSide, pSide, 0f, facing)
        box(sink, wx, wy, wz, 0.14f, 0.58f, 0.18f, 0.86f, 0.80f, 0.86f, pTop, pSide, pSide, pSide, 0f, facing)
        // Backsplash + faucet neck + spout
        box(sink, wx, wy, wz, 0.14f, 0.80f, 0.76f, 0.86f, 0.96f, 0.86f, pSide, pSide, pSide, pSide, 0f, facing)
        box(sink, wx, wy, wz, 0.46f, 0.80f, 0.66f, 0.54f, 0.96f, 0.74f, steel, steel, steel, steel, 0f, facing)
        box(sink, wx, wy, wz, 0.46f, 0.90f, 0.52f, 0.54f, 0.96f, 0.70f, steel, steel, steel, steel, 0f, facing)
    }

    /** Industrial 55-gallon hazard-red fuel drum with ribbed rims and brass bung cap. */
    private fun emitFuelBarrel(wx: Int, wy: Int, wz: Int, sink: VoxelMesher.QuadSink) {
        val side = CddaTileId.FUEL_BARREL_SIDE
        val top = CddaTileId.FUEL_BARREL_TOP
        val frame = CddaTileId.REINFORCED_FRAME
        box(sink, wx, wy, wz, 0.14f, 0.0f, 0.14f, 0.86f, 0.94f, 0.86f, top, side, frame, side)
        box(sink, wx, wy, wz, 0.12f, 0.92f, 0.12f, 0.88f, 0.97f, 0.88f, top, frame, frame, frame)
    }

    /** Retro gas-station fuel pump island dispenser with dial window, topper, and side hose. */
    private fun emitGasPump(wx: Int, wy: Int, wz: Int, facing: Int, sink: VoxelMesher.QuadSink) {
        val front = CddaTileId.GAS_PUMP_FRONT
        val steel = CddaTileId.CORRUGATED_STEEL
        val frame = CddaTileId.REINFORCED_FRAME
        // Concrete curb plinth + dispenser body
        box(sink, wx, wy, wz, 0.10f, 0.0f, 0.14f, 0.90f, 0.12f, 0.86f, steel, frame, frame, frame, 0f, facing)
        box(sink, wx, wy, wz, 0.18f, 0.12f, 0.24f, 0.82f, 1.0f, 0.76f, steel, steel, frame, front, 0f, facing)
        // Amber fuel grade crown beacon + hanging hose bar
        box(sink, wx, wy, wz, 0.30f, 0.94f, 0.34f, 0.70f, 1.0f, 0.66f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, frame, TileId.SWATCH_GOLD, 0.22f, facing)
        box(sink, wx, wy, wz, 0.82f, 0.30f, 0.44f, 0.90f, 0.82f, 0.54f, frame, frame, frame, frame, 0f, facing)
    }
}
