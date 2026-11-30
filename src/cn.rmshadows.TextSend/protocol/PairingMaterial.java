package protocol;

import java.security.SecureRandom;

/** 服务端一次启动的配对材料：PSK + PIN */
public final class PairingMaterial {
    private static final SecureRandom RNG = new SecureRandom();

    public final byte[] psk;
    public final String pskB64;
    public final String pin;

    public PairingMaterial(byte[] psk, String pin) {
        this.psk = psk;
        this.pskB64 = B64.enc(psk);
        this.pin = pin;
    }

    public static PairingMaterial generate() {
        byte[] psk = new byte[Protocol.PSK_LEN];
        RNG.nextBytes(psk);
        return new PairingMaterial(psk, randomPin());
    }

    /** 只换 PIN，保留 PSK（长密钥 / 扫码链接不变）。 */
    public PairingMaterial withRotatedPin() {
        return new PairingMaterial(java.util.Arrays.copyOf(psk, psk.length), randomPin());
    }

    private static String randomPin() {
        char[] digits = new char[Protocol.PIN_LEN];
        for (int i = 0; i < Protocol.PIN_LEN; i++) {
            digits[i] = (char) ('0' + RNG.nextInt(10));
        }
        return new String(digits);
    }

    public static boolean isValidPin(String pin) {
        return pin != null && pin.matches("\\d{" + Protocol.PIN_LEN + "}");
    }

    /** 自定义 PIN 开启且合法时用固定 PIN；否则随机 */
    public static PairingMaterial forSession(boolean customEnabled, String customPin) {
        if (customEnabled && isValidPin(customPin)) {
            byte[] psk = new byte[Protocol.PSK_LEN];
            RNG.nextBytes(psk);
            return new PairingMaterial(psk, customPin);
        }
        return generate();
    }

    public String toUri(String host, int port) {
        return toPskUri(host, port);
    }

    public String toPskUri(String host, int port) {
        return TsUri.format(host, port, pskB64);
    }

    public String toPinUri(String host, int port) {
        return TsUri.format(host, port, pin);
    }
}
