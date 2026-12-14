package org.esupportail.emargement.utils;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Signe le contenu du QR code de session pour qu'il ne puisse pas être fabriqué
 * par un participant.
 */
@Component
public class QrCodeSigner {

	private static final String ALGORITHM = "HmacSHA256";

	/** 16 octets suffisent et limitent la densité du QR code projeté. */
	private static final int SIGNATURE_LENGTH = 16;

	private final SecretKeySpec key;

	public QrCodeSigner(@Value("${emargement.qrcode.secret:}") String secret) {
		byte[] bytes;
		if (secret == null || secret.trim().isEmpty()) {
			// Clé aléatoire : à définir dans la configuration si plusieurs instances
			bytes = new byte[32];
			new SecureRandom().nextBytes(bytes);
		} else {
			bytes = secret.trim().getBytes(StandardCharsets.UTF_8);
		}
		this.key = new SecretKeySpec(bytes, ALGORITHM);
	}

	/** Retourne "payload.signature". */
	public String sign(String payload) {
		return payload + "." + signature(payload);
	}

	/** Retourne le payload si la signature est valide, sinon null. */
	public String verify(String signed) {
		if (signed == null) {
			return null;
		}
		int separator = signed.lastIndexOf('.');
		if (separator < 0) {
			return null;
		}
		String payload = signed.substring(0, separator);
		byte[] expected = signature(payload).getBytes(StandardCharsets.UTF_8);
		byte[] actual = signed.substring(separator + 1).getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, actual) ? payload : null;
	}

	private String signature(String payload) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(key);
			byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding()
					.encodeToString(Arrays.copyOf(digest, SIGNATURE_LENGTH));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Signature du QR code impossible", e);
		}
	}
}
