package io.kstreamer.container.ts

/**
 * Builds small, *valid* MPEG-TS packets for tests (PAT, PMT, PES). Short payloads
 * are front-padded with an adaptation field of stuffing bytes so the TS payload
 * equals the given bytes exactly — mirroring how real muxers stuff packets.
 */
object TsBuilder {
    const val PACKET_SIZE = 188

    /** A single 188-byte TS packet carrying [payload] (<= 184 bytes). */
    fun packet(pid: Int, payloadStart: Boolean, payload: ByteArray): ByteArray {
        require(payload.size <= 184) { "payload too big for one packet" }
        val pkt = ByteArray(PACKET_SIZE)
        pkt[0] = 0x47
        pkt[1] = (((if (payloadStart) 0x40 else 0x00)) or ((pid shr 8) and 0x1F)).toByte()
        pkt[2] = (pid and 0xFF).toByte()
        if (payload.size == 184) {
            pkt[3] = 0x10.toByte() // adaptation_field_control = 01 (payload only)
            payload.copyInto(pkt, 4)
        } else {
            pkt[3] = 0x30.toByte() // adaptation_field_control = 11 (adaptation + payload)
            val afLen = 183 - payload.size      // 1 flags byte + stuffing
            pkt[4] = afLen.toByte()
            if (afLen >= 1) {
                pkt[5] = 0x00                   // adaptation flags
                for (k in 6 until 5 + afLen) pkt[k] = 0xFF.toByte()
            }
            payload.copyInto(pkt, 5 + afLen)
        }
        return pkt
    }

    /** PAT mapping the first program to [pmtPid]. */
    fun pat(pmtPid: Int): ByteArray {
        val section = byteArrayOf(
            0x00,                               // table_id
            0xB0.toByte(), 0x0D,                // section_syntax + length=13
            0x00, 0x01,                         // transport_stream_id
            0x01,                               // version/current_next
            0x00, 0x00,                         // section_number, last
            0x00, 0x01,                         // program_number = 1
            (0xE0 or (pmtPid shr 8)).toByte(), (pmtPid and 0xFF).toByte(),
            0x00, 0x00, 0x00, 0x00,             // CRC (not validated)
        )
        return packet(0x00, true, withPointer(section))
    }

    /** PMT declaring one elementary stream [esPid] of [streamType] (0x1B = H.264). */
    fun pmt(pmtPid: Int, esPid: Int, streamType: Int): ByteArray {
        val body = byteArrayOf(
            0x02,                               // table_id
            0xB0.toByte(), 0x12,                // length = 18
            0x00, 0x01,                         // program_number
            0x01, 0x00, 0x00,                   // version, section, last
            (0xE0 or (esPid shr 8)).toByte(), (esPid and 0xFF).toByte(), // PCR_PID
            0xF0.toByte(), 0x00,                // program_info_length = 0
            streamType.toByte(),
            (0xE0 or (esPid shr 8)).toByte(), (esPid and 0xFF).toByte(),
            0xF0.toByte(), 0x00,                // ES_info_length = 0
            0x00, 0x00, 0x00, 0x00,             // CRC
        )
        return packet(pmtPid, true, withPointer(body))
    }

    /** A PES packet on [esPid] carrying [es] with presentation timestamp [pts90k]. */
    fun pes(esPid: Int, pts90k: Long, es: ByteArray): ByteArray {
        val header = byteArrayOf(
            0x00, 0x00, 0x01,                   // start code prefix
            0xE0.toByte(),                      // stream_id (video)
            0x00, 0x00,                         // PES_packet_length (0 = unbounded)
            0x80.toByte(),                      // '10' marker
            0x80.toByte(),                      // PTS_DTS_flags = 10 (PTS only)
            0x05,                               // PES_header_data_length
        ) + encodePts(pts90k)
        return packet(esPid, true, header + es)
    }

    private fun withPointer(section: ByteArray): ByteArray =
        byteArrayOf(0x00) + section             // pointer_field = 0

    private fun encodePts(pts: Long): ByteArray = byteArrayOf(
        (0x21 or (((pts shr 30) and 0x07).toInt() shl 1)).toByte(),
        ((pts shr 22) and 0xFF).toByte(),
        (0x01 or (((pts shr 15) and 0x7F).toInt() shl 1)).toByte(),
        ((pts shr 7) and 0xFF).toByte(),
        (0x01 or ((pts and 0x7F).toInt() shl 1)).toByte(),
    )
}
