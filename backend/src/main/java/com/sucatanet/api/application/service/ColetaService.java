package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.ColetaRequest;
import com.sucatanet.api.application.dto.ColetaResponse;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Coleta;
import com.sucatanet.api.domain.model.StatusColeta;
import com.sucatanet.api.domain.repository.ColetaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ColetaService {

    /** Máximo de coletas devolvidas numa busca. */
    static final int LIMITE_LISTA = 500;

    private final ColetaRepository coletaRepository;
    private final AuthService authService;

    @Transactional
    public ColetaResponse cadastrar(ColetaRequest request) {
        Coleta coleta = Coleta.builder()
                .usuario(authService.getAuthenticatedUsuario())
                .status(StatusColeta.PENDENTE)
                .build();
        preencher(coleta, request);
        coleta = coletaRepository.save(coleta);
        log.info("Coleta nº {} cadastrada: {}, {}", coleta.getId(), coleta.getNome(), coleta.getBairro());
        return ColetaResponse.from(coleta);
    }

    @Transactional
    public ColetaResponse atualizar(Long id, ColetaRequest request) {
        Coleta coleta = buscar(id);
        preencher(coleta, request);
        return ColetaResponse.from(coletaRepository.save(coleta));
    }

    @Transactional(readOnly = true)
    public List<ColetaResponse> listar(String busca, StatusColeta status) {
        String termo = busca == null || busca.isBlank() ? null
                : "%" + busca.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
        return coletaRepository.buscar(status, termo, PageRequest.of(0, LIMITE_LISTA)).stream()
                .map(ColetaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ColetaResponse buscarPorId(Long id) {
        return ColetaResponse.from(buscar(id));
    }

    @Transactional(readOnly = true)
    public long pendentes() {
        return coletaRepository.countByStatus(StatusColeta.PENDENTE);
    }

    /** Marca a coleta como feita ou volta para "a fazer". */
    @Transactional
    public ColetaResponse alterarStatus(Long id, StatusColeta status) {
        Coleta coleta = buscar(id);
        if (coleta.getStatus() != status) {
            coleta.setStatus(status);
            coleta.setRealizadaEm(status == StatusColeta.REALIZADA ? LocalDateTime.now(ZoneOffset.UTC) : null);
            coletaRepository.save(coleta);
            log.info("Coleta nº {}: {}", id, status);
        }
        return ColetaResponse.from(coleta);
    }

    @Transactional
    public void excluir(Long id) {
        Coleta coleta = buscar(id);
        coletaRepository.delete(coleta);
        log.info("Coleta nº {} excluída por {}", id, authService.getAuthenticatedUsuario().getLogin());
    }

    private Coleta buscar(Long id) {
        return coletaRepository.findDetalhe(id)
                .orElseThrow(() -> new ResourceNotFoundException("Coleta não encontrada: nº " + id));
    }

    private static void preencher(Coleta coleta, ColetaRequest r) {
        coleta.setNome(r.getNome().trim());
        coleta.setRua(r.getRua().trim());
        coleta.setNumero(r.getNumero().trim());
        coleta.setBairro(r.getBairro().trim());
        coleta.setTelefone(r.getTelefone().trim());
        String obs = r.getObservacao() == null ? null : r.getObservacao().trim();
        coleta.setObservacao(obs == null || obs.isEmpty() ? null : obs);
    }
}
