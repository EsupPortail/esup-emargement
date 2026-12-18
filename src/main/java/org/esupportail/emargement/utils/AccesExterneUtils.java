package org.esupportail.emargement.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Calendar;
import java.util.Date;

/** Token d'invitation et période de validité d'un accès externe. */
public final class AccesExterneUtils {

	private static final SecureRandom RANDOM = new SecureRandom();

	private AccesExterneUtils() {
	}

	public static String genererToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (byte b : digest) {
				hex.append(String.format("%02x", b));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** La liste des inscrits n'est visible qu'à partir du jour de l'épreuve. */
	public static Date debut(Date dateExamen) {
		Calendar jour = Calendar.getInstance();
		jour.setTime(dateExamen);
		jour.set(Calendar.HOUR_OF_DAY, 0);
		jour.set(Calendar.MINUTE, 0);
		jour.set(Calendar.SECOND, 0);
		jour.set(Calendar.MILLISECOND, 0);
		return jour.getTime();
	}

	/** Fin de l'épreuve plus une heure ; fin de journée si l'heure est inconnue. */
	public static Date fin(Date dateExamen, Date dateFin, Date finEpreuve) {
		Calendar jour = Calendar.getInstance();
		jour.setTime(debut(dateFin != null ? dateFin : dateExamen));
		if (finEpreuve == null) {
			jour.add(Calendar.DAY_OF_MONTH, 1);
		} else {
			// Calendar accepte java.sql.Time, contrairement à toInstant()
			Calendar heure = Calendar.getInstance();
			heure.setTime(finEpreuve);
			jour.set(Calendar.HOUR_OF_DAY, heure.get(Calendar.HOUR_OF_DAY));
			jour.set(Calendar.MINUTE, heure.get(Calendar.MINUTE));
			jour.add(Calendar.HOUR_OF_DAY, 1);
		}
		return jour.getTime();
	}
}
