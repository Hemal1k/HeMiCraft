---
title: Item Pipes
category: logistics
icon: hemicraft:wooden_pipe
order: 0
---
Pipes move items between inventories. They are metal tubes: two ingots and a glass make eight. An **extraction pipe**
(copper) pulls items out of the inventory next to it, but only when it gets EU (a cable or a generator next to it):
1 EU per item.
- **Tin** and **bronze item pipes**: plain transport; they do not connect to each other.
- **Fast item pipe** (gold): speeds items up. **Insulated item pipe** (rubber): does not connect to inventories.
- **Routing pipe** (refined iron): one output; the wrench picks it.
- **Sorting pipe** (diamond): right-click for a filter with one row per side. Filters only show items, they do not use them up.
- **Filtered extraction pipe** (emerald): extracts only what is in its filter.
- **Collector pipe** (obsidian): sucks in items lying nearby. **Void pipe**: deletes items. **Insertion pipe** (lead):
  fills inventories before it passes anything on.
!items hemicraft:wooden_pipe hemicraft:cobblestone_pipe hemicraft:stone_pipe hemicraft:gold_pipe hemicraft:iron_pipe hemicraft:diamond_pipe hemicraft:emerald_pipe hemicraft:obsidian_pipe hemicraft:void_pipe

Pipes take only what there is room for, so nothing spills.
Hoppers and machines can push items into any item pipe except the insulated one.

# Bulk crate
Holds 64 stacks of one kind of item and shows it on the front. Hoppers, pipes and comparators work with it.
!items hemicraft:bulk_crate

# Pipe gate
A pipe gate on a pipe gives a redstone signal while items pass (sensor) or closes the pipe while powered (valve). The
wrench switches the mode.
!items hemicraft:pipe_gate

# Cover plates and paint
A cover plate hides one side of any pipe behind a plate that looks like a block, so pipes can hide in walls and floors.
Craft one plain full block (no chests, slabs or machines) with a tin item pipe for six cover plates of that
block. Right-click a pipe side to fit one; sneak-right-click it with an empty hand to take it off. Cover plates are only
decoration: items and fluids still pass.

Dip a paintbrush in dye (craft them together) and right-click item pipes to paint them. A painted pipe connects only
to unpainted pipes and pipes of its own colour, so two lines can run side by side without merging. One dip paints 64
pipes; a clean brush washes paint off.
!items hemicraft:facade hemicraft:paintbrush
