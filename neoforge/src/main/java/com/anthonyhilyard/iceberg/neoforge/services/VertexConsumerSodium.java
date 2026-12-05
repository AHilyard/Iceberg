package com.anthonyhilyard.iceberg.neoforge.services;

import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;

public interface VertexConsumerSodium extends VertexConsumer, VertexBufferWriter 
{
	// Sodium 0.8.14+
	@Override
	void sodium$push(MemoryStack memoryStack, long pointer, int count, VertexFormat format);

	// Sodium < 0.8.14
	default void push(MemoryStack memoryStack, long pointer, int count, VertexFormat format)
	{
		sodium$push(memoryStack, pointer, count, format);
	}
}
