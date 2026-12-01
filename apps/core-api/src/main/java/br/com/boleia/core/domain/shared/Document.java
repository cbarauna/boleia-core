package br.com.boleia.core.domain.shared;

import java.util.Locale;

/**
 * CPF ou CNPJ com dígitos verificadores conferidos. Guardado só com os caracteres
 * significativos, sem pontuação e em maiúsculas.
 *
 * <p>Aceita o CNPJ alfanumérico (Receita Federal, IN RFB 2.229/2024, em vigor desde julho
 * de 2026): as 12 primeiras posições podem ter letras e os 2 dígitos verificadores continuam
 * numéricos. O cálculo é o mesmo módulo 11, com cada caractere valendo seu código ASCII menos 48
 * (os dígitos continuam valendo 0 a 9).
 */
public record Document(String value, Type type) {

    public enum Type { CPF, CNPJ }

    private static final int[] CNPJ_WEIGHTS_1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] CNPJ_WEIGHTS_2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    public static Document parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("Documento é obrigatório");
        }
        String value = raw.replaceAll("[\\s./-]", "").toUpperCase(Locale.ROOT);
        if (value.matches("\\d{11}")) {
            if (!validCpf(value)) {
                throw new DomainValidationException("CPF inválido");
            }
            return new Document(value, Type.CPF);
        }
        if (value.matches("[0-9A-Z]{12}\\d{2}")) {
            if (!validCnpj(value)) {
                throw new DomainValidationException("CNPJ inválido");
            }
            return new Document(value, Type.CNPJ);
        }
        throw new DomainValidationException("Documento deve ser um CPF (11 dígitos) ou um CNPJ (14 caracteres)");
    }

    /** Formata para exibição: 000.000.000-00 ou 00.000.000/0000-00. */
    public String formatted() {
        return type == Type.CPF
                ? value.replaceFirst("(.{3})(.{3})(.{3})(.{2})", "$1.$2.$3-$4")
                : value.replaceFirst("(.{2})(.{3})(.{3})(.{4})(.{2})", "$1.$2.$3/$4-$5");
    }

    private static boolean validCpf(String cpf) {
        if (allSame(cpf)) {
            return false;
        }
        return cpf.charAt(9) - '0' == cpfDigit(cpf, 9) && cpf.charAt(10) - '0' == cpfDigit(cpf, 10);
    }

    private static int cpfDigit(String cpf, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += (cpf.charAt(i) - '0') * (length + 1 - i);
        }
        return (sum * 10) % 11 % 10;
    }

    private static boolean validCnpj(String cnpj) {
        if (allSame(cnpj)) {
            return false;
        }
        return cnpj.charAt(12) - '0' == cnpjDigit(cnpj, CNPJ_WEIGHTS_1)
                && cnpj.charAt(13) - '0' == cnpjDigit(cnpj, CNPJ_WEIGHTS_2);
    }

    private static int cnpjDigit(String cnpj, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (cnpj.charAt(i) - '0') * weights[i];
        }
        int rest = sum % 11;
        return rest < 2 ? 0 : 11 - rest;
    }

    private static boolean allSame(String s) {
        return s.chars().allMatch(c -> c == s.charAt(0));
    }
}
