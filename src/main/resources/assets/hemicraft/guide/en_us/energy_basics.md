---
title: EU, Tiers and Cables
category: energy
icon: hemicraft:tin_cable
order: 0
---
Energy is measured in **EU** and moves in packets through cables. Each device has a **tier** that limits the packet
size it accepts:
- **LV** 32 EU/t, **MV** 128, **HV** 512, **EV** 2048 (glass fibre carries even 8192).
- A machine **refuses** packets above its tier and says so on its screen. In the settings you can make it explode instead.
- A cable carrying more than its capacity **burns**.

# Cables
- **Tin**: LV, cheapest, a little loss per block.
- **Copper**: MV. **Gold**: HV. **HV cable**: EV.
- Bare cables shock you when they carry power; **insulated** ones are safe.
- **Glass fibre**: any tier, almost no loss.
Every block of cable loses a fraction of an EU per packet, so keep lines short or use better cable.
!items hemicraft:tin_cable hemicraft:insulated_copper_cable hemicraft:insulated_gold_cable hemicraft:insulated_hv_cable hemicraft:glass_fibre_cable

# Control core
Right-click an insulated cable or glass fibre with **red alloy wire** to lay a control core into it (red stripe). It then also carries
the 16 bundled channels: redstone beside it lights white, bundled cables beside it light their channels, storage blocks light one channel
per sixteenth they are full. Machines on the cable hear it like redstone; a dyed **paintbrush** makes a machine listen to one channel.
Sneak + wrench takes the core out.
!items hemicraft:red_alloy_wire hemicraft:paintbrush

# Detector and splitter cables
Whole-block cables for 8192 EU/t. A **detector cable** gives a redstone signal while energy flows through it; a
**splitter cable** stops conducting while it has a redstone signal.
!items hemicraft:detector_cable hemicraft:splitter_cable

# Reinforced stone and glass
Stone and glass with advanced alloy, as blast resistant as obsidian. Good for reactor rooms.
!items hemicraft:reinforced_stone hemicraft:reinforced_glass
