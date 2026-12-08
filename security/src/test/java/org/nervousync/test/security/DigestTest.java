package org.nervousync.test.security;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.nervousync.exceptions.crypto.CryptoException;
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
                    "Test Using Larger Than Block-Size Key - Hash Key First", "0xaa",
                    "0xdd", "0xdd",
                    "0xcd", "0xcd",
                    "This is a test using a larger than block-size key and a larger than block-size data. The key needs to be hashed before being used by the HMAC algorithm.", "0xaa");

    static {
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
        STANDARD_RESULTS.put("SHA3-224",
                Map.of("", "6b4e03423667dbb73b6e15454f0eb1abd4597f9a1b078e3f5b5a6bc7",
                        "abc", "e642824c3f8cf24ad09234ee7d3c766fc9a3a5168d0c94ad73b46fdf",
                        "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "8a24108b154ada21c9fd5574494479ba5c7e7ab76ef264ead0fcce33",
                        "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "543e6868e1666c1a643630df77367ae5a62a85070a51c14cbf665cbc"));
        STANDARD_RESULTS.put("HmacSHA3-224", Map.of("Hi There", "3b16546bbc7be2706a031dcafd56373d9884367641d8c59af3c860f7",
                "what do ya want for nothing?", "7fdb8dd88bd2f60d1b798634ad386811c2cfc85bfaf5d52bbace5e66",
                "Test Using Larger Than Block-Size Key - Hash Key First", "27c07354ba8acddc90c3a43df14622a7a69f9a5f73a9a6db6d59401d"));
        STANDARD_RESULTS.put("SHA3-256",
                Map.of("", "a7ffc6f8bf1ed76651c14756a061d662f580ff4de43b49fa82d80a4b80f8434a",
                        "abc", "3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532",
                        "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "41c0dba2a9d6240849100376a8235e2c82e1b9998a999e21db32dd97496d3376",
                        "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "916f6061fe879741ca6469b43971dfdb28b1a32dc36cb3254e812be27aad1d18"));
        STANDARD_RESULTS.put("HmacSHA3-256", Map.of("Hi There", "ba85192310dffa96e2a3a40e69774351140bb7185e1202cdcc917589f95e16bb",
                "what do ya want for nothing?", "c7d4072e788877ae3596bbb0da73b887c9171f93095b294ae857fbe2645e1ba5",
                "Test Using Larger Than Block-Size Key - Hash Key First", "29313a30806e26573b68344c0ab2b4a4d9f7ba87f76f5d8ba1fa3fd2f3630e79"));
        STANDARD_RESULTS.put("SHA3-384",
                Map.of("", "0c63a75b845e4f7d01107d852e4c2485c51a50aaaa94fc61995e71bbee983a2ac3713831264adb47fb6bd1e058d5f004",
                        "abc", "ec01498288516fc926459f58e2c6ad8df9b473cb0fc08c2596da7cf0e49be4b298d88cea927ac7f539f1edf228376d25",
                        "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "991c665755eb3a4b6bbdfb75c78a492e8c56a22c5c4d7e429bfdbc32b9d4ad5aa04a1f076e62fea19eef51acd0657c22",
                        "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "79407d3b5916b59c3e30b09822974791c313fb9ecc849e406f23592d04f625dc8c709b98b43b3852b337216179aa7fc7"));
        STANDARD_RESULTS.put("HmacSHA3-384", Map.of("Hi There", "68d2dcf7fd4ddd0a2240c8a437305f61fb7334cfb5d0226e1bc27dc10a2e723a20d370b47743130e26ac7e3d532886bd",
                "what do ya want for nothing?", "f1101f8cbf9766fd6764d2ed61903f21ca9b18f57cf3e1a23ca13508a93243ce48c045dc007f26a21b3f5e0e9df4c20a",
                "Test Using Larger Than Block-Size Key - Hash Key First", "24968f592c0ff89ef5f131d1f18ca176a6cee5a7b0a426573d22760d7c4dec39fdd242dc9f330d10da2142065ff54581"));
        STANDARD_RESULTS.put("SHA3-512",
                Map.of("", "a69f73cca23a9ac5c8b567dc185a756e97c982164fe25859e0d1dcc1475c80a615b2123af1f5f94c11e3e9402c3ac558f500199d95b6d3e301758586281dcd26",
                        "abc", "b751850b1a57168a5693cd924b6b096e08f621827444f70d884f5d0240d2712e10e116e9192af3c91a7ec57647e3934057340b4cf408d5a56592f8274eec53f0",
                        "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "04a371e84ecfb5b8b77cb48610fca8182dd457ce6f326a0fd3d7ec2f1e91636dee691fbe0c985302ba1b0d8dc78c086346b533b49c030d99a27daf1139d6e75e",
                        "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "afebb2ef542e6579c50cad06d2e578f9f8dd6881d7dc824d26360feebf18a4fa73e3261122948efcfd492e74e82e2189ed0fb440d187f382270cb455f21dd185"));
        STANDARD_RESULTS.put("HmacSHA3-512", Map.of("Hi There", "eb3fbd4b2eaab8f5c504bd3a41465aacec15770a7cabac531e482f860b5ec7ba47ccb2c6f2afce8f88d22b6dc61380f23a668fd3888bb80537c0a0b86407689e",
                "what do ya want for nothing?", "5a4bfeab6166427c7a3647b747292b8384537cdb89afb3bf5665e4c5e709350b287baec921fd7ca0ee7a0c31d022a95e1fc92ba9d77df883960275beb4e62024",
                "Test Using Larger Than Block-Size Key - Hash Key First", "d618f49b9f57a7075cf97e70ece34cf038ca2a441c7f09b315989080ee726e4ee231aed6d9d5c9c45525a3c2ecf4f3be65232b02503ca89919a68d683980db63"));
        STANDARD_RESULTS.put("SHAKE128", Map.of("", "7f9c2ba4e88f827d616045507605853ed73b8093f6efbc88eb1a6eacfa66ef26",
                "abc", "5881092dd818bf5cf8a3ddb793fbcba74097d5c526a6d35f97b83351940f2cc8",
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "1a96182b50fb8c7e74e0a707788f55e98209b8d91fade8f32f8dd5cff7bf21f5",
                "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "7b6df6ff181173b6d7898d7ff63fb07b7c237daf471a5ae5602adbccef9ccf4b"));
        STANDARD_RESULTS.put("SHAKE256", Map.of("", "46b9dd2b0ba88d13233b3feb743eeb243fcd52ea62b81b82b50c27646ed5762fd75dc4ddd8c0f200cb05019d67b592f6fc821c49479ab48640292eacb3b7c4be",
                "abc", "483366601360a8771c6863080cc4114d8db44530f8f1e1ee4f94ea37e78b5739d5a15bef186a5386c75744c0527e1faa9f8726e462a12a4feb06bd8801e751e4",
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq", "4d8c2dd2435a0128eefbb8c36f6f87133a7911e18d979ee1ae6be5d4fd2e332940d8688a4e6a59aa8060f1f9bc996c05aca3c696a8b66279dc672c740bb224ec",
                "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu", "98be04516c04cc73593fef3ed0352ea9f6443942d6950e29a372a681c3deaf4535423709b02843948684e029010badcc0acd8303fc85fdad3eabf4f78cae1656"));
        STANDARD_RESULTS.put("SM3", Map.of("", "1ab21d8355cfa17f8e61194831e81a8f22bec8c728fefb747ed035eb5082aa2b",
                "abc", "66c7f0f462eeedd9d1f2d46bdc10e4e24167c4875cf2f7a2297da02b8f4ba8e0",
                "abcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcdabcd", "debe9ff92275b8a138604889c18e5a4d6fdb70e5387e5765293dcba39c0c5732"));
        STANDARD_RESULTS.put("HmacSM3", Map.of("Hi There", "51b00d1fb49832bfb01c3ce27848e59f871d9ba938dc563b338ca964755cce70",
                "what do ya want for nothing?", "2e87f1d16862e6d964b50a5200bf2b10b764faa9680a296a2405f24bec39f882",
                "Test Using Larger Than Block-Size Key - Hash Key First", "b4fd844e13342002f0b2e0690ea7741f1497d993a70494cea601e657bedf67a0",
                "0xdd", "60da3cc10e5b7aa344d4d0f7589c79e76c0ff1e5fdbbda5d1856dcbe144328b1",
                "0xcd", "b57c79be03472aeb8cada581dea332cb2ba83d19cb1b052dd07194def75fb8cd",
                "This is a test using a larger than block-size key and a larger than block-size data. The key needs to be hashed before being used by the HMAC algorithm.", "5acbdeb0c8c1ef3a99088fe51c0a1d5f4e1c175935f016aee74eb8056db18acb"));
    }

    @Test
    @Deprecated
    @Order(10)
    public void MD5() throws CryptoException {
        digest(STANDARD_RESULTS.get("MD5"), data -> ConvertUtils.bytesToHex(DigestUtils.MD5(data)));
        hmac(STANDARD_RESULTS.get("HmacMD5"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacMD5(key, data)), false);
    }

    @Test
    @Deprecated
    @Order(20)
    public void SHA1() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA1"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA1(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA1"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA1(key, data)), false);
    }

    @Test
    @Order(30)
    public void SHA224() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA224"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA224(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA224"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA224(key, data)), false);
    }

    @Test
    @Order(31)
    public void SHA256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA256(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA256"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA256(key, data)), false);
    }

    @Test
    @Order(32)
    public void SHA384() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA384"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA384(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA384"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA384(key, data)), false);
    }

    @Test
    @Order(33)
    public void SHA512() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512(key, data)), false);
    }

    @Test
    @Order(34)
    public void SHA512_224() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512_224"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512_224(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512_224"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512_224(key, data)), false);
    }

    @Test
    @Order(35)
    public void SHA512_256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA512_256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA512_256(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA512_256"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA512_256(key, data)), false);
    }

    @Test
    @Order(40)
    public void SHA3_224() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA3-224"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA3_224(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA3-224"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA3_224(key, data)), true);
    }

    @Test
    @Order(41)
    public void SHA3_256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA3-256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA3_256(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA3-256"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA3_256(key, data)), true);
    }

    @Test
    @Order(42)
    public void SHA3_384() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA3-384"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA3_384(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA3-384"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA3_384(key, data)), true);
    }

    @Test
    @Order(43)
    public void SHA3_512() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHA3-512"), data -> ConvertUtils.bytesToHex(DigestUtils.SHA3_512(data)));
        hmac(STANDARD_RESULTS.get("HmacSHA3-512"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSHA3_512(key, data)), true);
    }

    @Test
    @Order(44)
    public void SHAKE128() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHAKE128"), data -> ConvertUtils.bytesToHex(DigestUtils.SHAKE128(data)));
    }

    @Test
    @Order(45)
    public void SHAKE256() throws CryptoException {
        digest(STANDARD_RESULTS.get("SHAKE256"), data -> ConvertUtils.bytesToHex(DigestUtils.SHAKE256(data)));
    }

    @Test
    @Order(50)
    public void SM3() throws CryptoException {
        digest(STANDARD_RESULTS.get("SM3"), data -> ConvertUtils.bytesToHex(DigestUtils.SM3(data)));
        hmac(STANDARD_RESULTS.get("HmacSM3"), (key, data) -> ConvertUtils.bytesToHex(DigestUtils.HmacSM3(key, data)), false);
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

    private void hmac(final Map<String, String> resultMap, final Hmac hmac, boolean sha3) {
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
                    keyBytes = sha3 ? new byte[150] : new byte[131];
                    Arrays.fill(keyBytes, (byte) 0xaa);
                    break;
                case "0xdd":
                    keyBytes = new byte[50];
                    Arrays.fill(keyBytes, (byte) 0xaa);
                    data = new byte[50];
                    Arrays.fill((byte[]) data, (byte) 0xdd);
                    break;
                case "0xcd":
                    keyBytes = new byte[25];
                    for (int i = 0 ; i < keyBytes.length ; i++) {
                        keyBytes[i] = Byte.parseByte(Integer.toHexString(i + 1), 16);
                    }
                    data = new byte[50];
                    Arrays.fill((byte[]) data, (byte) 0xcd);
                    break;
                default:
                    keyBytes = key.getBytes();
                    break;
            }
            assertEquals(hmac.apply(keyBytes, data), entry.getValue());
        }
    }
}
