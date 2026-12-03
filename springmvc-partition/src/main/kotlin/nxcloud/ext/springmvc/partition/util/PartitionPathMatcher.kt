package nxcloud.ext.springmvc.partition.util

import org.apache.commons.lang3.StringUtils

internal object PartitionPathMatcher {

    private val MULTIPLE_SLASHES = Regex("/{2,}")

    fun resolveMappingUri(rawUri: String?, contextPath: String?): String {
        if (rawUri.isNullOrEmpty()) {
            return ""
        }
        val sanitizedUri = rawUri
            .split('/')
            .joinToString("/") { segment -> segment.substringBefore(';') }
            .replace(MULTIPLE_SLASHES, "/")

        val normalizedContextPath = contextPath
            ?.takeIf { it.isNotEmpty() && it != "/" }
            ?.replace(MULTIPLE_SLASHES, "/")
            ?.trimEnd('/')
            .orEmpty()

        val stripped = if (normalizedContextPath.isNotEmpty()) {
            when {
                sanitizedUri == normalizedContextPath -> ""
                sanitizedUri.startsWith("$normalizedContextPath/") ->
                    sanitizedUri.substring(normalizedContextPath.length)
                else -> StringUtils.substringAfter(sanitizedUri, normalizedContextPath)
            }
        } else {
            sanitizedUri
        }

        return if (stripped.isEmpty() || stripped.startsWith("/")) {
            stripped
        } else {
            "/$stripped"
        }
    }

    fun matchesPartition(mappingUri: String, partition: String): Boolean {
        val normalizedPartition = partition.trim('/')
        if (normalizedPartition.isEmpty()) {
            return false
        }
        val prefix = "/$normalizedPartition"
        return mappingUri == prefix || mappingUri.startsWith("$prefix/")
    }

}
