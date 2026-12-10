---
title: Nuclear Reactor
category: advanced
icon: hemicraft:nuclear_reactor
order: 10
---
The reactor makes EU from uranium. It runs only with a **redstone signal**. **Reactor chambers** placed against it add
columns to its grid (up to six chambers).
- **Fuel rods** (single, dual, quad; uranium or MOX) make energy and heat. Rods next to each other boost each other.
- **Heat vents** remove heat, **heat exchangers** spread it, **coolant cells** store it, **reflectors** send neutrons
  back, **plating** strengthens the hull.
- Depleted uranium rods leave **plutonium**, which makes MOX fuel.

# Danger
Heat that the components cannot handle goes into the hull. A hot hull sets fires, boils water and melts blocks;
at full heat the reactor **explodes**. A comparator next to it reads the hull heat: use it to cut the redstone signal.
!items hemicraft:nuclear_reactor hemicraft:reactor_chamber hemicraft:uranium_fuel_rod hemicraft:heat_vent hemicraft:component_heat_exchanger hemicraft:coolant_cell_10k hemicraft:neutron_reflector hemicraft:reactor_plating
