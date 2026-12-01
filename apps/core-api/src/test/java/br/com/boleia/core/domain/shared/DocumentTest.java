package br.com.boleia.core.domain.shared;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentTest {

    @Test
    void aceitaCpfComOuSemPontuacao() {
        Document cpf = Document.parse("529.982.247-25");
        assertEquals("52998224725", cpf.value());
        assertEquals(Document.Type.CPF, cpf.type());
        assertEquals("529.982.247-25", cpf.formatted());
    }

    @Test
    void aceitaCnpjNumerico() {
        Document cnpj = Document.parse("11.222.333/0001-81");
        assertEquals("11222333000181", cnpj.value());
        assertEquals(Document.Type.CNPJ, cnpj.type());
        assertEquals("11.222.333/0001-81", cnpj.formatted());
    }

    @Test
    void aceitaCnpjAlfanumericoDoExemploDaReceita() {
        Document cnpj = Document.parse("12.abc.345/01de-35");
        assertEquals("12ABC34501DE35", cnpj.value());
        assertEquals("12.ABC.345/01DE-35", cnpj.formatted());
    }

    @Test
    void recusaDigitoVerificadorErrado() {
        assertThrows(DomainValidationException.class, () -> Document.parse("529.982.247-24"));
        assertThrows(DomainValidationException.class, () -> Document.parse("11.222.333/0001-82"));
        assertThrows(DomainValidationException.class, () -> Document.parse("12.ABC.345/01DE-36"));
    }

    @Test
    void recusaSequenciasRepetidasEFormatosEstranhos() {
        assertThrows(DomainValidationException.class, () -> Document.parse("111.111.111-11"));
        assertThrows(DomainValidationException.class, () -> Document.parse("00000000000000"));
        assertThrows(DomainValidationException.class, () -> Document.parse("1234"));
        // Letras nos dígitos verificadores não são permitidas.
        assertThrows(DomainValidationException.class, () -> Document.parse("12ABC34501DEAB"));
    }
}
