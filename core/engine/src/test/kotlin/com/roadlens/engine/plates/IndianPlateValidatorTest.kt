package com.roadlens.engine.plates

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IndianPlateValidatorTest {

    @Test
    fun `accepts a standard plate with separators`() {
        val result = IndianPlateValidator.validate("KA 05 MJ 1234")
        assertThat(result.normalized).isEqualTo("KA05MJ1234")
        assertThat(result.status).isEqualTo(PlateStatus.HIGH_CONFIDENCE)
        assertThat(result.stateCode).isEqualTo("KA")
        assertThat(result.rtoCode).isEqualTo(5)
        assertThat(result.isValid).isTrue()
    }

    @Test
    fun `normalises lowercase and hyphens without changing characters`() {
        val result = IndianPlateValidator.validate("ka-05-mj-1234")
        assertThat(result.normalized).isEqualTo("KA05MJ1234")
        assertThat(result.status).isEqualTo(PlateStatus.HIGH_CONFIDENCE)
    }

    @Test
    fun `accepts Delhi style with embedded rto letter`() {
        val result = IndianPlateValidator.validate("DL 1C AB 1234")
        assertThat(result.normalized).isEqualTo("DL1CAB1234")
        assertThat(result.status).isEqualTo(PlateStatus.HIGH_CONFIDENCE)
        assertThat(result.stateCode).isEqualTo("DL")
    }

    @Test
    fun `recognises bharat series`() {
        val result = IndianPlateValidator.validate("22 BH 1234 AA")
        assertThat(result.status).isEqualTo(PlateStatus.BHARAT_SERIES)
        assertThat(result.normalized).isEqualTo("22BH1234AA")
    }

    @Test
    fun `unknown state code is unverified not valid`() {
        val result = IndianPlateValidator.validate("ZZ 01 AB 1234")
        assertThat(result.status).isEqualTo(PlateStatus.UNVERIFIED)
        assertThat(result.isValid).isFalse()
    }

    @Test
    fun `incomplete plate stays incomplete`() {
        val result = IndianPlateValidator.validate("KA 05 MJ 12")
        assertThat(result.status).isEqualTo(PlateStatus.INVALID)
        assertThat(result.normalized).isEqualTo("KA05MJ12")
        assertThat(result.normalized).hasLength(8)
    }

    @Test
    fun `empty input is invalid`() {
        val result = IndianPlateValidator.validate("   ")
        assertThat(result.status).isEqualTo(PlateStatus.INVALID)
        assertThat(result.normalized).isEmpty()
    }

    @Test
    fun `special issue plate is unverified`() {
        val result = IndianPlateValidator.validate("TEMP 1234")
        assertThat(result.status).isEqualTo(PlateStatus.UNVERIFIED)
    }
}
