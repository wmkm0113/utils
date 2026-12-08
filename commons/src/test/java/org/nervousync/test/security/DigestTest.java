package org.nervousync.test.security;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.nervousync.exceptions.crypto.CryptoException;
import org.nervousync.exceptions.utils.DataInvalidException;
import org.nervousync.test.BaseTest;
import org.nervousync.utils.commons.ConvertUtils;
import org.nervousync.utils.security.DigestUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class DigestTest extends BaseTest {

    private static final Map<String, Map<String, String>> STANDARD_RESULTS = new HashMap<>();
    private static final Map<String, String> HMAC_KEY =
            Map.of("Hi There", "0x0b",
                    "what do ya want for nothing?", "Jefe",
                    "Test Using Larger Than Block-Size Key - Hash Key First", "0xaa");

    static {
        STANDARD_RESULTS.put("CRC-16/ISO-IEC-14443-3-A", Map.of("", "0x6363","abc", "0xfdfd","123456789", "0xbf05"));
        STANDARD_RESULTS.put("CRC-32/JAMCRC", Map.of("", "0xffffffff","abc", "0xcadbbe3d","123456789", "0x340bc6d9"));
        STANDARD_RESULTS.put("CRC-4/INTERLAKEN", Map.of("", "0x0","abc", "0x5","123456789", "0xb"));
        STANDARD_RESULTS.put("CRC-16/TELEDISK", Map.of("", "0x0000","abc", "0x8089","123456789", "0x0fb3"));
        STANDARD_RESULTS.put("CRC-32/MPEG-2", Map.of("", "0xffffffff","abc", "0x9b73448c","123456789", "0x0376e6e7"));
        STANDARD_RESULTS.put("CRC-16/GSM", Map.of("", "0xffff","abc", "0x6229","123456789", "0xce3c"));
        STANDARD_RESULTS.put("CRC-6/GSM", Map.of("", "0x3f","abc", "0x35","123456789", "0x13"));
        STANDARD_RESULTS.put("CRC-7/UMTS", Map.of("", "0x00","abc", "0x5f","123456789", "0x61"));
        STANDARD_RESULTS.put("CRC-32/BZIP2", Map.of("", "0x00000000","abc", "0x648cbb73","123456789", "0xfc891918"));
        STANDARD_RESULTS.put("CRC-8/I-CODE", Map.of("", "0xfd","abc", "0x66","123456789", "0x7e"));
        STANDARD_RESULTS.put("CRC-16/IBM-SDLC", Map.of("", "0x0000","abc", "0x9e25","123456789", "0x906e"));
        STANDARD_RESULTS.put("CRC-16/LJ1200", Map.of("", "0x0000","abc", "0x15ff","123456789", "0xbdf4"));
        STANDARD_RESULTS.put("CRC-10/ATM", Map.of("", "0x000","abc", "0x3b2","123456789", "0x199"));
        STANDARD_RESULTS.put("CRC-8/NRSC-5", Map.of("", "0xff","abc", "0xe2","123456789", "0xf7"));
        STANDARD_RESULTS.put("CRC-5/USB", Map.of("", "0x00","abc", "0x16","123456789", "0x19"));
        STANDARD_RESULTS.put("CRC-7/ROHC", Map.of("", "0x7f","abc", "0x4a","123456789", "0x53"));
        STANDARD_RESULTS.put("CRC-12/UMTS", Map.of("", "0x000","abc", "0x6f5","123456789", "0xdaf"));
        STANDARD_RESULTS.put("CRC-8/BLUETOOTH", Map.of("", "0x00","abc", "0xaa","123456789", "0x26"));
        STANDARD_RESULTS.put("CRC-14/GSM", Map.of("", "0x3fff","abc", "0x3762","123456789", "0x30ae"));
        STANDARD_RESULTS.put("CRC-8/SMBUS", Map.of("", "0x00","abc", "0x5f","123456789", "0xf4"));
        STANDARD_RESULTS.put("CRC-8/TECH-3250", Map.of("", "0xff","abc", "0xf7","123456789", "0x97"));
        STANDARD_RESULTS.put("CRC-5/G-704", Map.of("", "0x00","abc", "0x17","123456789", "0x07"));
        STANDARD_RESULTS.put("CRC-16/MODBUS", Map.of("", "0xffff","abc", "0x5749","123456789", "0x4b37"));
        STANDARD_RESULTS.put("CRC-12/DECT", Map.of("", "0x000","abc", "0xaf6","123456789", "0xf5b"));
        STANDARD_RESULTS.put("CRC-7/MMC", Map.of("", "0x00","abc", "0x3e","123456789", "0x75"));
        STANDARD_RESULTS.put("CRC-16/CMS", Map.of("", "0xffff","abc", "0x44d8","123456789", "0xaee7"));
        STANDARD_RESULTS.put("CRC-24/FLEXRAY-A", Map.of("", "0xfedcba","abc", "0xd21ea8","123456789", "0x7979bd"));
        STANDARD_RESULTS.put("CRC-24/FLEXRAY-B", Map.of("", "0xabcdef","abc", "0x4c32d6","123456789", "0x1f23b8"));
        STANDARD_RESULTS.put("CRC-32/ISO-HDLC", Map.of("", "0x00000000","abc", "0x352441c2","123456789", "0xcbf43926"));
        STANDARD_RESULTS.put("CRC-21/CAN-FD", Map.of("", "0x000000","abc", "0x1ccff1","123456789", "0x0ed841"));
        STANDARD_RESULTS.put("CRC-8/LTE", Map.of("", "0x00","abc", "0xf5","123456789", "0xea"));
        STANDARD_RESULTS.put("CRC-15/CAN", Map.of("", "0x0000","abc", "0x6ab2","123456789", "0x059e"));
        STANDARD_RESULTS.put("CRC-24/LTE-A", Map.of("", "0x000000","abc", "0x9ff359","123456789", "0xcde703"));
        STANDARD_RESULTS.put("CRC-30/CDMA", Map.of("", "0x00000000","abc", "0x18462cac","123456789", "0x04c34abf"));
        STANDARD_RESULTS.put("CRC-3/GSM", Map.of("", "0x7","abc", "0x6","123456789", "0x4"));
        STANDARD_RESULTS.put("CRC-24/LTE-B", Map.of("", "0x000000","abc", "0x9a5a36","123456789", "0x23ef52"));
        STANDARD_RESULTS.put("CRC-24/OPENPGP", Map.of("", "0xb704ce","abc", "0xba1c7b","123456789", "0x21cf02"));
        STANDARD_RESULTS.put("CRC-12/CDMA2000", Map.of("", "0xfff","abc", "0x79d","123456789", "0xd4d"));
        STANDARD_RESULTS.put("CRC-16/MAXIM-DOW", Map.of("", "0xffff","abc", "0x68c7","123456789", "0x44c2"));
        STANDARD_RESULTS.put("CRC-16/XMODEM", Map.of("", "0x0000","abc", "0x9dd6","123456789", "0x31c3"));
        STANDARD_RESULTS.put("CRC-64/ECMA-182", Map.of("", "0x0000000000000000","abc", "0x66501a349a0e0855","123456789", "0x6c40df5f0b497347"));
        STANDARD_RESULTS.put("CRC-6/G-704", Map.of("", "0x00","abc", "0x10","123456789", "0x06"));
        STANDARD_RESULTS.put("CRC-24/OS-9", Map.of("", "0x000000","abc", "0xe5aa2a","123456789", "0x200fa5"));
        STANDARD_RESULTS.put("CRC-16/DNP", Map.of("", "0xffff","abc", "0xe957","123456789", "0xea82"));
        STANDARD_RESULTS.put("CRC-32/AIXM", Map.of("", "0x00000000","abc", "0x9590b5b0","123456789", "0x3010bf7f"));
        STANDARD_RESULTS.put("CRC-10/CDMA2000", Map.of("", "0x3ff","abc", "0x38e","123456789", "0x233"));
        STANDARD_RESULTS.put("CRC-6/CDMA2000-A", Map.of("", "0x3f","abc", "0x0f","123456789", "0x0d"));
        STANDARD_RESULTS.put("CRC-6/CDMA2000-B", Map.of("", "0x3f","abc", "0x12","123456789", "0x3b"));
        STANDARD_RESULTS.put("CRC-16/TMS37157", Map.of("", "0x3791","abc", "0x70e6","123456789", "0x26b1"));
        STANDARD_RESULTS.put("CRC-16/UMTS", Map.of("", "0x0000","abc", "0xcadb","123456789", "0xfee8"));
        STANDARD_RESULTS.put("CRC-32/XFER", Map.of("", "0x00000000","abc", "0x3eb041d1","123456789", "0xbd0be338"));
        STANDARD_RESULTS.put("CRC-8/ROHC", Map.of("", "0xff","abc", "0x24","123456789", "0xd0"));
        STANDARD_RESULTS.put("CRC-16/DECT-R", Map.of("", "0x0001","abc", "0x1a21","123456789", "0x007e"));
        STANDARD_RESULTS.put("CRC-8/WCDMA", Map.of("", "0x00","abc", "0x2b","123456789", "0x25"));
        STANDARD_RESULTS.put("CRC-8/DVB-S2", Map.of("", "0x00","abc", "0x5a","123456789", "0xbc"));
        STANDARD_RESULTS.put("CRC-15/MPT1327", Map.of("", "0x0001","abc", "0x6c1a","123456789", "0x2566"));
        STANDARD_RESULTS.put("CRC-16/DECT-X", Map.of("", "0x0000","abc", "0x1a20","123456789", "0x007f"));
        STANDARD_RESULTS.put("CRC-6/DARC", Map.of("", "0x00","abc", "0x05","123456789", "0x26"));
        STANDARD_RESULTS.put("CRC-16/DDS-110", Map.of("", "0x800d","abc", "0xeedb","123456789", "0x9ecf"));
        STANDARD_RESULTS.put("CRC-32/ISCSI", Map.of("", "0x00000000","abc", "0x364b3fb7","123456789", "0xe3069283"));
        STANDARD_RESULTS.put("CRC-16/USB", Map.of("", "0x0000","abc", "0xa8b6","123456789", "0xb4c8"));
        STANDARD_RESULTS.put("CRC-8/MIFARE-MAD", Map.of("", "0xc7","abc", "0x41","123456789", "0x99"));
        STANDARD_RESULTS.put("CRC-8/AUTOSAR", Map.of("", "0x00","abc", "0x41","123456789", "0xdf"));
        STANDARD_RESULTS.put("CRC-16/KERMIT", Map.of("", "0x0000","abc", "0x58e9","123456789", "0x2189"));
        STANDARD_RESULTS.put("CRC-16/IBM-3740", Map.of("", "0xffff","abc", "0x514a","123456789", "0x29b1"));
        STANDARD_RESULTS.put("CRC-4/G-704", Map.of("", "0x0","abc", "0xe","123456789", "0x7"));
        STANDARD_RESULTS.put("CRC-16/RIELLO", Map.of("", "0x554d","abc", "0x0caf","123456789", "0x63d0"));
        STANDARD_RESULTS.put("CRC-16/EN-13757", Map.of("", "0xffff","abc", "0x571c","123456789", "0xc2b7"));
        STANDARD_RESULTS.put("CRC-16/NRSC-5", Map.of("", "0xffff","abc", "0xeb3a","123456789", "0xa066"));
        STANDARD_RESULTS.put("CRC-14/DARC", Map.of("", "0x0000","abc", "0x30f3","123456789", "0x082d"));
        STANDARD_RESULTS.put("CRC-31/PHILIPS", Map.of("", "0x00000000","abc", "0x057164d9","123456789", "0x0ce9e46c"));
        STANDARD_RESULTS.put("CRC-5/EPC-C1G2", Map.of("", "0x09","abc", "0x06","123456789", "0x00"));
        STANDARD_RESULTS.put("CRC-32/BASE91-D", Map.of("", "0x00000000","abc", "0x5832f57e","123456789", "0x87315576"));
        STANDARD_RESULTS.put("CRC-16/ARC", Map.of("", "0x0000","abc", "0x9738","123456789", "0xbb3d"));
        STANDARD_RESULTS.put("CRC-16/MCRF4XX", Map.of("", "0xffff","abc", "0x61da","123456789", "0x6f91"));
        STANDARD_RESULTS.put("CRC-16/T10-DIF", Map.of("", "0x0000","abc", "0x443b","123456789", "0xd0db"));
        STANDARD_RESULTS.put("CRC-64/XZ", Map.of("", "0x0000000000000000","abc", "0x2cd8094a1a277627","123456789", "0x995dc9bbdf1939fa"));
        STANDARD_RESULTS.put("CRC-24/INTERLAKEN", Map.of("", "0x000000","abc", "0x74fc06","123456789", "0xb4f3e6"));
        STANDARD_RESULTS.put("CRC-3/ROHC", Map.of("", "0x7","abc", "0x3","123456789", "0x6"));
        STANDARD_RESULTS.put("CRC-13/BBC", Map.of("", "0x0000","abc", "0x10fd","123456789", "0x04fa"));
        STANDARD_RESULTS.put("CRC-11/UMTS", Map.of("", "0x000","abc", "0x066","123456789", "0x061"));
        STANDARD_RESULTS.put("CRC-16/SPI-FUJITSU", Map.of("", "0x1d0f","abc", "0x8cda","123456789", "0xe5cc"));
        STANDARD_RESULTS.put("CRC-10/GSM", Map.of("", "0x3ff","abc", "0x30b","123456789", "0x12a"));
        STANDARD_RESULTS.put("CRC-8/DARC", Map.of("", "0x00","abc", "0x0d","123456789", "0x15"));
        STANDARD_RESULTS.put("CRC-8/OPENSAFETY", Map.of("", "0x00","abc", "0xd7","123456789", "0x3e"));
        STANDARD_RESULTS.put("CRC-12/GSM", Map.of("", "0xfff","abc", "0xcf6","123456789", "0xb34"));
        STANDARD_RESULTS.put("CRC-32/CKSUM", Map.of("", "0xffffffff","abc", "0xd3e8c673","123456789", "0x765e7680"));
        STANDARD_RESULTS.put("CRC-16/PROFIBUS", Map.of("", "0x0000","abc", "0xbdea","123456789", "0xa819"));
        STANDARD_RESULTS.put("CRC-8/GSM-B", Map.of("", "0xff","abc", "0xaa","123456789", "0x94"));
        STANDARD_RESULTS.put("CRC-8/GSM-A", Map.of("", "0x00","abc", "0x6b","123456789", "0x37"));
        STANDARD_RESULTS.put("CRC-8/SAE-J1850", Map.of("", "0x00","abc", "0x9a","123456789", "0x4b"));
        STANDARD_RESULTS.put("CRC-8/CDMA2000", Map.of("", "0xff","abc", "0x33","123456789", "0xda"));
        STANDARD_RESULTS.put("CRC-8/MAXIM-DOW", Map.of("", "0x00","abc", "0x42","123456789", "0xa1"));
        STANDARD_RESULTS.put("CRC-16/GENIBUS", Map.of("", "0x0000","abc", "0xaeb5","123456789", "0xd64e"));
        STANDARD_RESULTS.put("CRC-8/I-432-1", Map.of("", "0x55","abc", "0x0a","123456789", "0xa1"));
        STANDARD_RESULTS.put("CRC-17/CAN-FD", Map.of("", "0x00000","abc", "0x1cd05","123456789", "0x04f03"));
        STANDARD_RESULTS.put("CRC-16/OPENSAFETY-B", Map.of("", "0x0000","abc", "0xeda2","123456789", "0x20fe"));
        STANDARD_RESULTS.put("CRC-32/CD-ROM-EDC", Map.of("", "0x00000000","abc", "0x911614f3","123456789", "0x6ec2edc4"));
        STANDARD_RESULTS.put("CRC-16/OPENSAFETY-A", Map.of("", "0x0000","abc", "0xac17","123456789", "0x5d38"));
        STANDARD_RESULTS.put("CRC-32/AUTOSAR", Map.of("", "0x00000000","abc", "0xebe963c8","123456789", "0x1697d06a"));
        STANDARD_RESULTS.put("CRC-16/CDMA2000", Map.of("", "0xffff","abc", "0xf9c7","123456789", "0x4c06"));
        STANDARD_RESULTS.put("CRC-11/FLEXRAY", Map.of("", "0x01a","abc", "0x4b2","123456789", "0x5a3"));
        STANDARD_RESULTS.put("CRC-24/BLE", Map.of("", "0xaaaaaa","abc", "0x8276fe","123456789", "0xc25a56"));
        STANDARD_RESULTS.put("MD5", Map.of("", "d41d8cd98f00b204e9800998ecf8427e",
                "abc", "900150983cd24fb0d6963f7d28e17f72",
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "8215ef0796a20bcaaae116d3876c664a"));
        STANDARD_RESULTS.put("HmacMD5", Map.of("Hi There", "5ccec34ea9656392457fa1ac27f08fbc",
                "what do ya want for nothing?", "750c783e6ab0b503eaa86e310a5db738"));
        STANDARD_RESULTS.put("SHA1", Map.of("", "da39a3ee5e6b4b0d3255bfef95601890afd80709",
                "abc", "a9993e364706816aba3e25717850c26c9cd0d89d",
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "84983e441c3bd26ebaae4aa1f95129e5e54670f1"));
        STANDARD_RESULTS.put("HmacSHA1", Map.of("Hi There", "b617318655057264e28bc0b6fb378c8ef146be00",
                "what do ya want for nothing?", "effcdf6ae5eb2fa2d27416d5f184df9c259a7c79"));
        STANDARD_RESULTS.put("SHA224", Map.of("", "d14a028c2a3a2bc9476102bb288234c415a2b01f828ea62ac5b3e42f",
                "abc", "23097d223405d8228642a477bda255b32aadbce4bda0b3f7e36c9da7"));
        STANDARD_RESULTS.put("HmacSHA224", Map.of("Hi There", "896fb1128abbdf196832107cd49df33f47b4b1169912ba4f53684b22",
                "what do ya want for nothing?", "a30e01098bc6dbbf45690f3a7e9e6d0f8bbea2a39e6148008fd05e44",
                "Test Using Larger Than Block-Size Key - Hash Key First", "95e9a0db962095adaebe9b2d6f0dbce2d499f112f2d2b7273fa6870e"));
        STANDARD_RESULTS.put("SHA256", Map.of("", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                "abc", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1"));
        STANDARD_RESULTS.put("HmacSHA256", Map.of("Hi There", "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",
                "what do ya want for nothing?", "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
                "Test Using Larger Than Block-Size Key - Hash Key First", "60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54"));
        STANDARD_RESULTS.put("SHA384", Map.of("", "38b060a751ac96384cd9327eb1b1e36a21fdb71114be07434c0cc7bf63f6e1da274edebfe76f65fbd51ad2f14898b95b",
                "abc", "cb00753f45a35e8bb5a03d699ac65007272c32ab0eded1631a8b605a43ff5bed8086072ba1e7cc2358baeca134c825a7"));
        STANDARD_RESULTS.put("HmacSHA384", Map.of("Hi There", "afd03944d84895626b0825f4ab46907f15f9dadbe4101ec682aa034c7cebc59cfaea9ea9076ede7f4af152e8b2fa9cb6",
                "what do ya want for nothing?", "af45d2e376484031617f78d2b58a6b1b9c7ef464f5a01b47e42ec3736322445e8e2240ca5e69e2c78b3239ecfab21649",
                "Test Using Larger Than Block-Size Key - Hash Key First", "4ece084485813e9088d2c63a041bc5b44f9ef1012a2b588f3cd11f05033ac4c60c2ef6ab4030fe8296248df163f44952"));
        STANDARD_RESULTS.put("SHA512", Map.of("", "cf83e1357eefb8bdf1542850d66d8007d620e4050b5715dc83f4a921d36ce9ce47d0d13c5d85f2b0ff8318d2877eec2f63b931bd47417a81a538327af927da3e",
                "abc", "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f"));
        STANDARD_RESULTS.put("HmacSHA512", Map.of("Hi There", "87aa7cdea5ef619d4ff0b4241a1d6cb02379f4e2ce4ec2787ad0b30545e17cdedaa833b7d6b8a702038b274eaea3f4e4be9d914eeb61f1702e696c203a126854",
                "what do ya want for nothing?", "164b7a7bfcf819e2e395fbe73b56e0a387bd64222e831fd610270cd7ea2505549758bf75c05a994a6d034f65f8f0e6fdcaeab1a34d4a6b4b636e070a38bce737",
                "Test Using Larger Than Block-Size Key - Hash Key First", "80b24263c7c1a3ebb71493c1dd7be8b49b46d1f41b4aeec1121b013783f8f3526b56d037e05f2598bd0fd2215d6a1e5295e64f73f63f0aec8b915a985d786598"));
        STANDARD_RESULTS.put("SHA512_224", Map.of("", "6ed0dd02806fa89e25de060c19d3ac86cabb87d6a0ddd05c333b84f4",
                "abc", "4634270f707b6a54daae7530460842e20e37ed265ceee9a43e8924aa",
                "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "23fec5bb94d60b23308192640b0c453335d664734fe40e7268674af9"));
        STANDARD_RESULTS.put("HmacSHA512_224", Map.of("Hi There", "b244ba01307c0e7a8ccaad13b1067a4cf6b961fe0c6a20bda3d92039",
                "what do ya want for nothing?", "4a530b31a79ebcce36916546317c45f247d83241dfb818fd37254bde",
                "Test Using Larger Than Block-Size Key - Hash Key First", "29bef8ce88b54d4226c3c7718ea9e32ace2429026f089e38cea9aeda"));
        STANDARD_RESULTS.put("SHA512_256", Map.of("", "c672b8d1ef56ed28ab87c3622c5114069bdd3ad7b8f9737498d0c01ecef0967a",
                "abc", "53048e2681941ef99b2e29b76b4c7dabe4c2d0c634fc6d46e0e2f13107e7af23",
                "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "3928e184fb8690f840da3988121d31be65cb9d3ef83ee6146feac861e19b563a"));
        STANDARD_RESULTS.put("HmacSHA512_256", Map.of("Hi There", "9f9126c3d9c3c330d760425ca8a217e31feae31bfe70196ff81642b868402eab",
                "what do ya want for nothing?", "6df7b24630d5ccb2ee335407081a87188c221489768fa2020513b2d593359456",
                "Test Using Larger Than Block-Size Key - Hash Key First", "87123c45f7c537a404f8f47cdbedda1fc9bec60eeb971982ce7ef10e774e6539"));
    }

    @Test
    @Order(0)
    public void CRC() throws CryptoException, DataInvalidException {
        for (String algorithm : DigestUtils.registeredCRC()) {
            Map<String, String> results = STANDARD_RESULTS.get(algorithm);
            for (Map.Entry<String, String> entry : results.entrySet()) {
                assertEquals(DigestUtils.CRC(algorithm, entry.getKey()), entry.getValue());
            }
        }
    }

    @Test
    @Deprecated
    @Order(10)
    public void MD5() throws CryptoException {
        digest(STANDARD_RESULTS.get("MD5"), data -> ConvertUtils.bytesToHex(DigestUtils.MD5(data)));
        hmac(STANDARD_RESULTS.get("HmacMD5"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacMD5(key, data)));
    }

    @Test
    @Deprecated
    @Order(20)
    public void SHA1() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA1"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA1(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA1"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA1(key, data)));
    }

    @Test
    @Order(30)
    public void SHA224() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA224"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA224(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA224"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA224(key, data)));
    }

    @Test
    @Order(31)
    public void SHA256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA256(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA256"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA256(key, data)));
    }

    @Test
    @Order(32)
    public void SHA384() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA384"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA384(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA384"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA384(key, data)));
    }

    @Test
    @Order(33)
    public void SHA512() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512(key, data)));
    }

    @Test
    @Order(34)
    public void SHA512_224() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512_224"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512_224(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512_224"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512_224(key, data)));
    }

    @Test
    @Order(35)
    public void SHA512_256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512_256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512_256(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512_256"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512_256(key, data)));
    }

    @FunctionalInterface
    private interface Digest {
        String apply(final Object data);
    }

    @FunctionalInterface
    private interface Hmac {
        String apply(final byte[] key, final Object data);
    }

    private void digest(final Map<String, String> resultMap, final Digest digest) {
        for (Map.Entry<String, String> entry : resultMap.entrySet()) {
            assertEquals(digest.apply(entry.getKey()), entry.getValue());
        }
    }

    private void hmac(final Map<String, String> resultMap, final Hmac hmac) {
        for (Map.Entry<String, String> entry : resultMap.entrySet()) {
            String key = Optional.ofNullable(HMAC_KEY.get(entry.getKey()))
                    .orElseThrow(() -> new IllegalArgumentException("Unknown key: " + entry.getKey()));
            byte[] keyBytes;
            Object data = entry.getKey();
            switch (key) {
                case "0x0b":
                    keyBytes = new byte[20];
                    Arrays.fill(keyBytes, (byte) 0x0b);
                    break;
                case "0xaa":
                    keyBytes = new byte[131];
                    Arrays.fill(keyBytes, (byte) 0xaa);
                    break;
                default:
                    keyBytes = key.getBytes();
                    break;
            }
            assertEquals(hmac.apply(keyBytes, data), entry.getValue());
        }
    }
}
