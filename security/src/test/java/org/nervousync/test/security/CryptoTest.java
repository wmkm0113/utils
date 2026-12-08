package org.nervousync.test.security;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.exceptions.crypto.CryptoException;
import org.nervousync.security.CryptoAdaptor;
import org.nervousync.test.BaseTest;
import org.nervousync.utils.cert.CertificateUtils;
import org.nervousync.utils.commons.DateTimeUtils;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.security.CryptoUtils;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.RSAPrivateKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class CryptoTest extends BaseTest {

    private static final String ORIGINAL_STRING = "Test测试TestTest测试TestTestTest测试TestTestTestTest测试TestTestTestTestTest测试TestTestTestTestTestTest测试TestTestTestTestTestTestTest测试TestTestTestTestTest测试";

    private static final String MODULUS = "b03d0b864320ffd2f3ebe84e3e59217ab4a3691262931634ab308b69ae1cb158c8affd02bbc3ab87e923804f7a135078b73cffafc8c1b557403fd96b0e22cec65c2767f9a6f028d80c64bdc601caaf2b74f1d0dac9ecf3837b0222ea9aa46a5b4613eb9b1a9dec2ec88d75653606085658e7858a2b0fc039de85213ef3b51dd3";
    private static final String EXPONENT = "1f51b1df19c5df009f9d604aab54ce98ce4a2ded78fc1799a3847c79fad99980a425764a8a90a2c683dd6dbb71ffc5b0b62b8e6ab03c105c618c1738a9a9f0e1ce2779294edb5df516bfd88e13f55eec0efc48f100034eca1553008fafb9d78af9811a5a82c3a67cea7b886a108112e00f2aa55597b042004033170839729f0d";
    private static final String ENC_STRING = "MDPhu/kIwQzdlLNkJkYxyYdqz8w5CqcWBWNEuodal/pdoAHsc/U5BcPKFZdskGjJ0rVJZMivlnc0UDBhpo9WgJvOA8qm2lkfaQfSlZxtUjSxchsdsKlzsjiMaCXxacXI22wg9lbWbjmuxs1hFfmnLrwThyBwp+TkIxgaDugmk38=";

    static Stream<Arguments> cryptoArgs() {
        List<Arguments> arguments = new ArrayList<>();
        for (String mode : List.of("ECB", "CBC", "CTR", "CTS", "CFB", "CFB8", "OFB", "OFB8")) {
            for (String padding : List.of("NoPadding", "PKCS5Padding", "PKCS7Padding", "ISO10126Padding", "X9.23Padding")) {
                if (ignore(mode, padding)) {
                    continue;
                }
                arguments.add(Arguments.of(mode, padding));
            }
        }
        return arguments.stream();
    }

    static Stream<Arguments> aesArgs() {
        List<Arguments> arguments = new ArrayList<>();
        for (int length : List.of(128, 192, 256)) {
            for (String mode : List.of("ECB", "CBC", "CTR", "CTS", "CFB", "CFB8", "OFB", "OFB8", "CFB128", "OFB128")) {
                for (String padding : List.of("NoPadding", "PKCS5Padding", "PKCS7Padding", "ISO10126Padding", "X9.23Padding")) {
                    if (ignore(mode, padding)) {
                        continue;
                    }
                    arguments.add(Arguments.of(length, mode, padding));
                }
            }
        }
        return arguments.stream();
    }

    static boolean ignore(final String mode, final String padding) {
	    return switch (padding) {
		    case "NoPadding" -> "ECB".equalsIgnoreCase(mode) || "CBC".equalsIgnoreCase(mode);
		    case "ISO10126Padding" -> "CTR".equalsIgnoreCase(mode) || "CTS".equalsIgnoreCase(mode);
		    default -> false;
	    };
    }

    @Order(0)
    @ParameterizedTest
    @MethodSource("aesArgs")
    public void AES(final int length, final String mode, final String padding) {
        byte[] aesKey = switch (length) {
	        case 128 -> CryptoUtils.AES128Key();
	        case 192 -> CryptoUtils.AES192Key();
	        case 256 -> CryptoUtils.AES256Key();
	        default -> throw new IllegalArgumentException("Invalid AES type");
        };
	    this.logger.info("Crypto_Key_Length", "AES" + length, StringUtils.base64Encode(aesKey));
        byte[] iv = CryptoUtils.generateIV("AES", mode);
        CryptoAdaptor encryptProvider = CryptoUtils.AESEncryptor(mode, padding, aesKey, iv);
        encryptProvider.append(ORIGINAL_STRING);
        String encResult = StringUtils.base64Encode(encryptProvider.finish());
        this.logger.info("Encrypt_Result", "AES", mode, padding, encResult);
        CryptoAdaptor decryptProvider = CryptoUtils.AESDecryptor(mode, padding, aesKey, iv);
        decryptProvider.append(StringUtils.base64Decode(encResult));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }

    @Order(10)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void DES(final String mode, final String padding) throws CryptoException {
        byte[] desKey = CryptoUtils.DESKey();
        this.logger.info("Crypto_Key_Length", "DES", StringUtils.base64Encode(desKey));
        byte[] iv = CryptoUtils.generateIV("DES", mode);
        CryptoAdaptor encryptProvider = CryptoUtils.DESEncryptor(mode, padding, desKey, iv);
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", "DES", mode, padding, encResult);
        CryptoAdaptor decryptProvider = CryptoUtils.DESDecryptor(mode, padding, desKey, iv);
        decryptProvider.append(StringUtils.base64Decode(encResult));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }

    @Order(20)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void tripleDES(final String mode, final String padding) throws CryptoException {
        byte[] desKey = CryptoUtils.TripleDESKey();
        this.logger.info("Crypto_Key_Length", "TripleDES", StringUtils.base64Encode(desKey));
        byte[] iv = CryptoUtils.generateIV("DESede", mode);
        CryptoAdaptor encryptProvider = CryptoUtils.TripleDESEncryptor(mode, padding, desKey, iv);
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", "DESede", mode, padding, encResult);
        CryptoAdaptor decryptProvider = CryptoUtils.TripleDESDecryptor(mode, padding, desKey, iv);
        decryptProvider.append(StringUtils.base64Decode(encResult));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }

    @Order(40)
    @ParameterizedTest
    @ValueSource(strings = {
            "PKCS1Padding", "OAEPWithSHA-1AndMGF1Padding", "OAEPWithSHA-224AndMGF1Padding",
            "OAEPWithSHA-256AndMGF1Padding", "OAEPWithSHA-384AndMGF1Padding", "OAEPWithSHA-512AndMGF1Padding"
    })
    public void RSACrypto(final String padding) throws CryptoException {
        //  Generate RSA certificate
        KeyPair keyPair = CryptoUtils.RSAKeyPair();
        if (padding.equalsIgnoreCase("OAEPWithSHA-512AndMGF1Padding")) {
            //  Minimum key size was 2048 when padding mode is "OAEPWithSHA-512AndMGF1Padding"
            keyPair = CryptoUtils.RSAKeyPair(2048);
        }
        //  Testing for encrypting and decrypt data using RSA
        CryptoAdaptor encryptProvider = CryptoUtils.RSAEncryptor(padding, keyPair.getPublic());
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", "RSA", "ECB", padding, encResult);
        CryptoAdaptor decryptProvider = CryptoUtils.RSADecryptor(padding, keyPair.getPrivate());
        decryptProvider.append(StringUtils.base64Decode(encResult));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }

    @Test
    @Order(45)
    public void RSASign() throws CryptoException {
        KeyPair keyPair = CryptoUtils.RSAKeyPair();
        String randomString = StringUtils.randomString(128);
        CryptoAdaptor signProvider = CryptoUtils.RSASigner(keyPair.getPrivate());
        byte[] signBytes = signProvider.finish(randomString);
        this.logger.info("Signature_Result", randomString, "RSA", StringUtils.base64Encode(signBytes));
        CryptoAdaptor verifyProvider = CryptoUtils.RSAVerifier(keyPair.getPublic());
        verifyProvider.append(randomString);
        assertTrue(verifyProvider.verify(signBytes));
    }

    @Test
    @Order(50)
    public void JS_RSA() throws CryptoException, NoSuchAlgorithmException, InvalidKeySpecException {
        BigInteger modulus = new BigInteger(MODULUS, 16);
        BigInteger privateExponent = new BigInteger(EXPONENT, 16);
        BigInteger publicExponent = new BigInteger("10001", 16);

        RSAPublicKeySpec publicKeySpec = new RSAPublicKeySpec(modulus, publicExponent);
        PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(publicKeySpec);
        RSAPrivateKeySpec privateKeySpec = new RSAPrivateKeySpec(modulus, privateExponent);
        PrivateKey privateKey = KeyFactory.getInstance("RSA").generatePrivate(privateKeySpec);
        CryptoAdaptor encryptProvider = CryptoUtils.RSAEncryptor("PKCS1Padding", publicKey);
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", "RSA", "None", "PKCS1Padding", encResult);

        CryptoAdaptor decryptProvider = CryptoUtils.RSADecryptor("NoPadding", privateKey);
        decryptProvider.append(StringUtils.base64Decode(ENC_STRING));
        assertEquals("abc中文\uD83D\uDE42", new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }

    @Order(60)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void RC2(final String mode, final String padding) throws CryptoException {
        RC("RC2", mode, padding);
    }

    @Test
    @Order(70)
    public void SM2() throws CryptoException {
        KeyPair keyPair = CryptoUtils.SM2KeyPair();
        long currentTime = DateTimeUtils.currentTimeMillis();
        byte[] pkcs5 = CertificateUtils.PKCS12(keyPair, IDUtils.snowflake(),
                new Date(currentTime - 30 * 24 * 60 * 60 * 1000L), new Date(currentTime + 30 * 24 * 60 * 60 * 1000L),
                "CERT", "CERT", "changeit", null, "SM3withSM2");
        this.logger.info("Certificate_Result", "SM2", StringUtils.base64Encode(pkcs5));
        X509Certificate x509Certificate =
                CertificateUtils.x509(pkcs5, "CERT", "changeit", keyPair.getPublic(), Boolean.TRUE);
        if (x509Certificate == null) {
            return;
        }
        PublicKey publicKey = x509Certificate.getPublicKey();
        CryptoAdaptor encryptProvider = CryptoUtils.SM2Encryptor(publicKey);
        //  Default mode: C1C2C3
        byte[] mode0Bytes = encryptProvider.finish(ORIGINAL_STRING);
        String mode0Result = StringUtils.base64Encode(mode0Bytes);
        byte[] mode1Bytes = CryptoUtils.C1C2C3toC1C3C2(mode0Bytes);
        String mode1Result = StringUtils.base64Encode(mode1Bytes);
        this.logger.info("SM2_Encrypt_Result", mode0Result, "C1C2C3");
        this.logger.info("SM2_Encrypt_Result", mode1Result, "C1C3C2");
        CryptoAdaptor decryptProvider = CryptoUtils.SM2Decryptor(keyPair.getPrivate());
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(StringUtils.base64Decode(mode0Result)), StandardCharsets.UTF_8));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(CryptoUtils.C1C3C2toC1C2C3(StringUtils.base64Decode(mode1Result))), StandardCharsets.UTF_8));
        String randomString = StringUtils.randomString(128);
        CryptoAdaptor signProvider = CryptoUtils.SM2Signer(keyPair.getPrivate());
        byte[] signBytes = signProvider.finish(randomString);
        this.logger.info("Signature_Result", randomString, "SM2", StringUtils.base64Encode(signBytes));
        CryptoAdaptor verifyProvider = CryptoUtils.SM2Verifier(publicKey);
        verifyProvider.append(randomString);
        assertTrue(verifyProvider.verify(signBytes));
    }

    @Order(80)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void RC5(final String mode, final String padding) throws CryptoException {
        RC("RC5", mode, padding);
    }

    @Order(90)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void RC6(final String mode, final String padding) throws CryptoException {
        RC("RC6", mode, padding);
    }

    @Order(100)
    @ParameterizedTest
    @MethodSource("cryptoArgs")
    public void Blowfish(final String mode, final String padding) throws CryptoException {
        byte[] blowfishKey = CryptoUtils.BlowfishKey();
        byte[] iv = CryptoUtils.generateIV("Blowfish", mode);
        CryptoAdaptor encryptProvider = CryptoUtils.BlowfishEncryptor(mode, padding, blowfishKey, iv);
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", "Blowfish", mode, padding, encResult);
        CryptoAdaptor decryptProvider = CryptoUtils.BlowfishDecryptor(mode, padding, blowfishKey, iv);
        this.logger.info("Decrypt_Result", "Blowfish", mode, padding,
                new String(decryptProvider.finish(StringUtils.base64Decode(encResult)), StandardCharsets.UTF_8));
    }

    private void RC(final String algorithm, final String mode, final String padding) throws CryptoException {
        byte[] rcKey, iv = CryptoUtils.generateIV(algorithm, mode);
        CryptoAdaptor encryptProvider, decryptProvider;
        switch (algorithm) {
            case "RC2":
                rcKey = CryptoUtils.RC2Key();
                encryptProvider = CryptoUtils.RC2Encryptor(mode, padding, rcKey, iv);
                decryptProvider = CryptoUtils.RC2Decryptor(mode, padding, rcKey, iv);
                break;
            case "RC5":
                rcKey = CryptoUtils.RC5Key();
                encryptProvider = CryptoUtils.RC5Encryptor(mode, padding, rcKey, iv);
                decryptProvider = CryptoUtils.RC5Decryptor(mode, padding, rcKey, iv);
                break;
            case "RC6":
                rcKey = CryptoUtils.RC6Key();
                encryptProvider = CryptoUtils.RC6Encryptor(mode, padding, rcKey, iv);
                decryptProvider = CryptoUtils.RC6Decryptor(mode, padding, rcKey, iv);
                break;
            default:
                throw new IllegalArgumentException("Unknown algorithm: " + algorithm);
        }

        this.logger.info("Crypto_Key_Length", algorithm, StringUtils.base64Encode(rcKey));
        String encResult = StringUtils.base64Encode(encryptProvider.finish(ORIGINAL_STRING));
        this.logger.info("Encrypt_Result", algorithm, mode, padding, encResult);
        decryptProvider.append(StringUtils.base64Decode(encResult));
        assertEquals(ORIGINAL_STRING, new String(decryptProvider.finish(), StandardCharsets.UTF_8));
    }
}
