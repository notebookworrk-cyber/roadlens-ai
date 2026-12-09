package com.roadlens.engine.mask

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MaskTest {

    private val width = 10
    private val height = 10

    private fun rectMask(): Mask {
        val data = FloatArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in 2 until 6 && y in 3 until 6) 1f else 0f
        }
        return Mask(width, height, data)
    }

    @Test
    fun `computes area bounding box and centroid`() {
        val mask = rectMask()
        assertThat(mask.area()).isEqualTo(12)
        val box = mask.boundingBox()
        assertThat(box).isNotNull()
        assertThat(box!!.left).isEqualTo(2f)
        assertThat(box.top).isEqualTo(3f)
        assertThat(box.right).isEqualTo(6f)
        assertThat(box.bottom).isEqualTo(6f)
        val centroid = mask.centroid()!!
        assertThat(centroid.first).isWithin(0.01f).of(3.5f)
        assertThat(centroid.second).isWithin(0.01f).of(4.0f)
    }

    @Test
    fun `iou of identical masks is one`() {
        val mask = rectMask()
        assertThat(mask.iou(mask)).isWithin(0.001f).of(1f)
    }

    @Test
    fun `empty mask has no bounding box`() {
        val empty = Mask(width, height, FloatArray(width * height))
        assertThat(empty.boundingBox()).isNull()
        assertThat(empty.area()).isEqualTo(0)
    }

    @Test
    fun `crop extracts the requested region`() {
        val mask = rectMask()
        val crop = mask.crop(com.roadlens.engine.geometry.Box(2f, 3f, 6f, 6f))!!
        assertThat(crop.width).isEqualTo(4)
        assertThat(crop.height).isEqualTo(3)
        assertThat(crop.area()).isEqualTo(12)
    }
}
