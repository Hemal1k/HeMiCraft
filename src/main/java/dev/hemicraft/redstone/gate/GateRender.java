package dev.hemicraft.redstone.gate;

/**
 * Client snapshot of a gate: its face slot, rotation, kind, the side masks of its inputs and outputs and the sides that
 * currently carry a signal.
 */
public record GateRender(int face, int rotation, GateKind kind, int inputs, int outputs, int on) {
}
