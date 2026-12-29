package org.mods.themes;

import net.i2p.crypto.eddsa.EdDSAEngine;
import net.i2p.crypto.eddsa.EdDSAPrivateKey;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** JWTs stay in the native HTTPS client. The Studio document never receives a token. */
final class QWeatherSigner {
    private static final long CLOCK_SKEW_SECONDS = 30L;
    private static final long JWT_LIFETIME_SECONDS = 900L;

    private QWeatherSigner() { }

    private static String part(JSONObject data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                data.toString().getBytes(StandardCharsets.UTF_8));
    }

    static String token(String credentialId, String developerId, String projectId, String privateKeyBase64,
            long nowSeconds) throws Exception {
        long issued = nowSeconds - CLOCK_SKEW_SECONDS;
        String header = part(new JSONObject().put("alg","EdDSA").put("kid",credentialId));
        String claims = part(new JSONObject().put("iss",developerId)
                .put("sub",projectId).put("iat",issued).put("exp",issued + JWT_LIFETIME_SECONDS));
        String input = header+"."+claims;
        byte[] key = Base64.getDecoder().decode(privateKeyBase64);
        EdDSAEngine engine = new EdDSAEngine();
        engine.initSign(new EdDSAPrivateKey(new PKCS8EncodedKeySpec(key)));
        byte[] signature = engine.signOneShot(input.getBytes(StandardCharsets.US_ASCII));
        return input+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
    }
}
