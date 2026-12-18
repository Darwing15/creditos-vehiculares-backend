package pe.sotomayor.creditos.security.domain.model;

import java.nio.charset.StandardCharsets;

/**
 * Define los limites compartidos por el cambio y el restablecimiento de contraseña.
 *
 * @author DarwinG
 */
public final class PasswordPolicy {

    /**
     * Longitud minima para una contraseña nueva.
     */
    public static final int MIN_LENGTH = 15;

    /**
     * Longitud maxima en bytes admitida por BCrypt.
     */
    public static final int BCRYPT_MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    /**
     * Comprueba el tamaño de una contraseña antes de codificarla con BCrypt.
     *
     * @param password contraseña sin normalizar, o nula si se valida por separado
     * @return si el valor es nulo o cabe en el limite de bytes
     */
    public static boolean fitsBcrypt(String password) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
    }
}
