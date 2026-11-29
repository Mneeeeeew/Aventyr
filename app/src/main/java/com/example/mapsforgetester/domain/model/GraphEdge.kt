package com.example.mapsforgetester.domain.model

/**
 * Represents a directed or bi-directional road segment connecting two nodes.
 * Preserves required attributes from GeoPackage file: u, v, key, length, geometry, highway, maxspeed, osmid.
 */
data class GraphEdge(
    val id: Long,
    val u: Long,
    val v: Long,
    val key: Long = 0L,
    val length: Double,
    val geometry: ByteArray? = null,
    val highway: String? = null,
    val maxspeed: String? = null,
    val osmid: String? = null,
    val name: String = "",
    val isOneWay: Boolean = false
) {
    val sourceNodeId: Long get() = u
    val targetNodeId: Long get() = v
    val distanceMeters: Double get() = length

    constructor(
        id: Long,
        sourceNodeId: Long,
        targetNodeId: Long,
        distanceMeters: Double,
        name: String,
        isOneWay: Boolean = false
    ) : this(
        id = id,
        u = sourceNodeId,
        v = targetNodeId,
        key = 0L,
        length = distanceMeters,
        geometry = null,
        highway = null,
        maxspeed = null,
        osmid = null,
        name = name,
        isOneWay = isOneWay
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GraphEdge) return false

        if (id != other.id) return false
        if (u != other.u) return false
        if (v != other.v) return false
        if (key != other.key) return false
        if (length != other.length) return false
        if (highway != other.highway) return false
        if (maxspeed != other.maxspeed) return false
        if (osmid != other.osmid) return false
        if (name != other.name) return false
        if (isOneWay != other.isOneWay) return false
        if (geometry != null) {
            if (other.geometry == null) return false
            if (!geometry.contentEquals(other.geometry)) return false
        } else if (other.geometry != null) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + u.hashCode()
        result = 31 * result + v.hashCode()
        result = 31 * result + key.hashCode()
        result = 31 * result + length.hashCode()
        result = 31 * result + (highway?.hashCode() ?: 0)
        result = 31 * result + (maxspeed?.hashCode() ?: 0)
        result = 31 * result + (osmid?.hashCode() ?: 0)
        result = 31 * result + name.hashCode()
        result = 31 * result + isOneWay.hashCode()
        result = 31 * result + (geometry?.contentHashCode() ?: 0)
        return result
    }
}
