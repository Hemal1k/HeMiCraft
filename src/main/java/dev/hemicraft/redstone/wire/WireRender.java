package dev.hemicraft.redstone.wire;

/** Client model snapshot of one face wire. {@code argb} tints the greyscale wire texture. */
public record WireRender(int face, WireKind kind, int argb, int links, int external) {
}
