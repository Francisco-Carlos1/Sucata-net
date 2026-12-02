package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MaterialRequest;
import com.sucatanet.api.application.dto.MaterialResponse;
import com.sucatanet.api.domain.exception.MaterialDuplicadoException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private MaterialRepository materialRepository;
    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    @InjectMocks
    private MaterialService service;

    private MaterialRequest request(String nome) {
        MaterialRequest r = new MaterialRequest();
        r.setNome(nome);
        r.setUnidadeMedida(UnidadeMedida.KG);
        r.setEstoqueMinimo(new BigDecimal("50"));
        r.setPreco(new BigDecimal("12.30"));
        return r;
    }

    private Material material(Long id, String nome) {
        return Material.builder().id(id).nome(nome).unidadeMedida(UnidadeMedida.KG).build();
    }

    @Test
    void criarRemoveEspacosDoNome() {
        when(materialRepository.existsByNomeIgnoreCase("Alumínio")).thenReturn(false);
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> inv.getArgument(0));

        MaterialResponse resp = service.criar(request("  Alumínio  "));

        assertThat(resp.getNome()).isEqualTo("Alumínio");
        assertThat(resp.getEstoqueMinimo()).isEqualByComparingTo("50");
        assertThat(resp.isAtivo()).isTrue();
    }

    @Test
    void criarComNomeDuplicadoEhRecusado() {
        when(materialRepository.existsByNomeIgnoreCase("Cobre")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(request("Cobre")))
                .isInstanceOf(MaterialDuplicadoException.class);
        verify(materialRepository, never()).save(any());
    }

    @Test
    void atualizarComNomeDeOutroMaterialEhRecusado() {
        when(materialRepository.findById(1L)).thenReturn(Optional.of(material(1L, "Cobre")));
        when(materialRepository.existsByNomeIgnoreCaseAndIdNot("Ferro", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(1L, request("Ferro")))
                .isInstanceOf(MaterialDuplicadoException.class);
    }

    @Test
    void atualizarMaterialInexistenteLancaNotFound() {
        when(materialRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(99L, request("Ferro")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void desativarComMovimentacoesFazSoftDelete() {
        Material cobre = material(1L, "Cobre");
        when(materialRepository.findById(1L)).thenReturn(Optional.of(cobre));
        when(movimentacaoRepository.existsByMaterialId(1L)).thenReturn(true);

        service.desativar(1L);

        assertThat(cobre.getAtivo()).isFalse();
        verify(materialRepository).save(cobre);
        verify(materialRepository, never()).delete(any());
    }

    @Test
    void desativarSemMovimentacoesExcluiDeVez() {
        Material cobre = material(1L, "Cobre");
        when(materialRepository.findById(1L)).thenReturn(Optional.of(cobre));
        when(movimentacaoRepository.existsByMaterialId(1L)).thenReturn(false);

        service.desativar(1L);

        verify(materialRepository).delete(cobre);
        verify(materialRepository, never()).save(any());
    }

    @Test
    void alertaDeEstoqueSoDisparaQuandoHaMinimoDefinido() {
        Material semMinimo = material(1L, "A");
        assertThat(semMinimo.isEmAlerta()).isFalse();

        Material abaixo = material(2L, "B");
        abaixo.setEstoqueMinimo(new BigDecimal("10"));
        abaixo.setQuantidadeAtual(new BigDecimal("10"));
        assertThat(abaixo.isEmAlerta()).isTrue();

        abaixo.setQuantidadeAtual(new BigDecimal("10.01"));
        assertThat(abaixo.isEmAlerta()).isFalse();
    }
}
