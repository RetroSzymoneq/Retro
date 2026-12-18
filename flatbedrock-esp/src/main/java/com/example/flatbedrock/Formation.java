package com.example.flatbedrock;

import net.minecraft.util.math.Box;

/** A detected straight bedrock strip. length is 3 or 4. */
public record Formation(Box box, int length) {
}
