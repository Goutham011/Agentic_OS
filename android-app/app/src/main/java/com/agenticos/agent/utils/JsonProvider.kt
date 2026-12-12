package com.agenticos.agent.utils

import android.graphics.Rect
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.serializersModuleOf

object JsonProvider {
    val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = false
            serializersModule = serializersModuleOf(Rect::class, RectKSerializer)
        }
}

/**
 * Serializer for [Rect] used by @Contextual fields in accessibility
 * screen-content models. Encoded as a JSON array [left, top, right, bottom].
 */
@OptIn(kotlinx.serialization.InternalSerializationApi::class)
object RectKSerializer : KSerializer<Rect> {
    override val descriptor: SerialDescriptor =
        buildSerialDescriptor("android.graphics.Rect", StructureKind.LIST)

    override fun serialize(
        encoder: Encoder,
        value: Rect,
    ) {
        val composite = encoder.beginStructure(descriptor)
        composite.encodeIntElement(descriptor, 0, value.left)
        composite.encodeIntElement(descriptor, 1, value.top)
        composite.encodeIntElement(descriptor, 2, value.right)
        composite.encodeIntElement(descriptor, 3, value.bottom)
        composite.endStructure(descriptor)
    }

    override fun deserialize(decoder: Decoder): Rect {
        val composite = decoder.beginStructure(descriptor)
        val l = composite.decodeIntElement(descriptor, 0)
        val t = composite.decodeIntElement(descriptor, 1)
        val r = composite.decodeIntElement(descriptor, 2)
        val b = composite.decodeIntElement(descriptor, 3)
        composite.endStructure(descriptor)
        return Rect(l, t, r, b)
    }
}
