package gondola.lyrics.model.codec

import com.google.protobuf.DescriptorProtos.FileDescriptorSet
import com.google.protobuf.Descriptors
import com.google.protobuf.DynamicMessage

internal object ProtobufSupport {
    private val schemas by lazy {
        val descriptors = requireNotNull(javaClass.getResourceAsStream("/schema.gen.bin")).use { FileDescriptorSet.parseFrom(it) }
        val sources = descriptors.fileList.associateBy { it.name }
        val files = mutableMapOf<String, Descriptors.FileDescriptor>()
        fun build(name: String): Descriptors.FileDescriptor {
            files[name]?.let { return it }
            val source = sources.getValue(name)
            val file = Descriptors.FileDescriptor.buildFrom(source, source.dependencyList.map(::build).toTypedArray())
            files[name] = file
            return file
        }
        val messages = mutableMapOf<String, Descriptors.Descriptor>()
        fun collect(message: Descriptors.Descriptor) {
            messages[message.fullName] = message
            message.nestedTypes.forEach(::collect)
        }
        sources.keys.forEach { build(it).messageTypes.forEach(::collect) }
        messages
    }

    /**
     * Builds the reference message from schema descriptors independently of native field mappings.
     */
    fun official(name: String, vararg values: Pair<String, Any>): DynamicMessage {
        val descriptor = schemas.getValue(name)
        val builder = DynamicMessage.newBuilder(descriptor)
        for ((fieldName, value) in values) {
            val field = requireNotNull(descriptor.findFieldByName(fieldName))
            val entries = if (field.isRepeated) value as List<*> else listOf(value)
            for (entry in entries) {
                val converted = when {
                    field.javaType == Descriptors.FieldDescriptor.JavaType.ENUM -> field.enumType.findValueByNumberCreatingIfUnknown(entry as Int)
                    field.type == Descriptors.FieldDescriptor.Type.UINT32 -> (entry as Long).toInt()
                    else -> requireNotNull(entry)
                }
                if (field.isRepeated) {
                    builder.addRepeatedField(field, converted)
                } else {
                    builder.setField(field, converted)
                }
            }
        }
        return builder.build()
    }
}
