package org.mods.themes;

import com.calendarmods.BuildConfig;
import net.i2p.crypto.eddsa.EdDSAEngine;
import net.i2p.crypto.eddsa.EdDSAPrivateKey;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** JWTs stay in the native HTTPS client. The Studio document never receives a token. */
final class QWeatherSigner {
    private QWeatherSigner() { }

    private static String part(JSONObject data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                data.toString().getBytes(StandardCharsets.UTF_8));
    }

    static String token() throws Exception {
        long issued = System.currentTimeMillis()/1000L - 30;
        String header = part(new JSONObject().put("alg","EdDSA").put("kid",BuildConfig.QWEATHER_CREDENTIAL_ID));
        String claims = part(new JSONObject().put("iss",BuildConfig.QWEATHER_DEVELOPER_ID)
                .put("sub",BuildConfig.QWEATHER_PROJECT_ID).put("iat",issued).put("exp",issued+900));
        String input = header+"."+claims;
        byte[] key = Base64.getDecoder().decode(BuildConfig.QWEATHER_PRIVATE_KEY_BASE64);
        EdDSAEngine engine = new EdDSAEngine();
        engine.initSign(new EdDSAPrivateKey(new PKCS8EncodedKeySpec(key)));
        byte[] signature = engine.signOneShot(input.getBytes(StandardCharsets.US_ASCII));
        return input+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
    }
}
