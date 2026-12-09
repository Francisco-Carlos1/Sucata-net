import { Component, DoCheck, ElementRef, HostListener, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { CompraService, MaterialService, NotificationService } from '../../../core/services';
import {
  CompraRequest, FORMAS_PAGAMENTO, FormaPagamento, Material, StatusPagamento, UltimoPreco, VendedorSugestao
} from '../../../core/models';
import { centavos, dataCurtaBr, isoDia, lerNumero, paraCampo, qtdBr, unidade } from '../compras-util';

/** Compra em andamento guardada no aparelho, para não perder se a página fechar. */
const CHAVE_RASCUNHO = 'sucatanet.rascunhoCompra';
/** Quantos dias para trás a data da compra pode ir (igual ao servidor). */
const DIAS_RETROATIVOS = 7;
/** Depois de quanto tempo esperando avisamos que o servidor pode estar iniciando. */
const ESPERA_AVISO_MS = 5000;

interface Rascunho {
  vendedorNome: string;
  chavePix: string;
  dataCompra: string;
  formaPagamento: FormaPagamento;
  statusPagamento: StatusPagamento;
  observacao: string;
  itens: { materialId: number; quantidade: number; preco: number }[];
  salvoEm: string;
}

interface ItemNaTela {
  material: Material;
  quantidade: number;
  preco: number;
  total: number;
}

@Component({
  selector: 'app-purchase-form',
  templateUrl: './purchase-form.component.html',
  styleUrls: ['./purchase-form.component.css']
})
export class PurchaseFormComponent implements OnInit, DoCheck, OnDestroy {
  @ViewChild('campoMaterial') campoMaterial?: ElementRef<HTMLSelectElement>;

  readonly formas = FORMAS_PAGAMENTO;
  readonly unidade = unidade;
  readonly qtdBr = qtdBr;

  // Dados da compra
  vendedorNome = '';
  chavePix = '';
  formaPagamento: FormaPagamento = 'PIX';
  statusPagamento: StatusPagamento = 'PENDENTE';
  observacao = '';
  dataCompra = isoDia();
  readonly hoje = isoDia();
  readonly dataMinima = isoDia(new Date(Date.now() - DIAS_RETROATIVOS * 86400000));

  // Material sendo adicionado
  materialId: number | null = null;
  quantidade = '';
  preco = '';
  erroItem = '';

  itens: ItemNaTela[] = [];
  materiais: Material[] = [];
  vendedores: VendedorSugestao[] = [];
  carregando = true;
  salvando = false;
  /** Mostra "servidor iniciando" quando o carregamento ou o registro demoram. */
  demorando = false;
  /** A compra na tela veio de um rascunho guardado. */
  rascunhoRecuperado = false;
  private ultimos = new Map<number, UltimoPreco>();
  private rascunhoJson = '';
  private registrada = false;
  private timerEspera?: ReturnType<typeof setTimeout>;

  constructor(
    private compraService: CompraService,
    private materialService: MaterialService,
    private notify: NotificationService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.esperar(true);
    this.materialService.listar().subscribe({
      next: m => {
        this.materiais = m.filter(x => x.ativo);
        this.carregando = false;
        this.esperar(false);
        this.recuperarRascunho();
      },
      error: () => {
        this.carregando = false;
        this.esperar(false);
        this.notify.error('Não foi possível carregar os materiais. Verifique a internet e recarregue a página.');
      }
    });
    this.compraService.vendedores().subscribe({ next: v => this.vendedores = v, error: () => {} });
    this.carregarUltimosPrecos();
  }

  ngDoCheck(): void {
    this.salvarRascunho();
  }

  ngOnDestroy(): void {
    clearTimeout(this.timerEspera);
  }

  /** Avisa o navegador antes de fechar ou recarregar a página com uma compra não registrada. */
  @HostListener('window:beforeunload', ['$event'])
  aoSairDaPagina(e: BeforeUnloadEvent): void {
    if (this.itens.length > 0 && !this.registrada) {
      e.preventDefault();
      e.returnValue = '';
    }
  }

  get dataRetroativa(): boolean {
    return !!this.dataCompra && this.dataCompra !== this.hoje;
  }

  get dataCompraBr(): string {
    return this.dataCompra ? dataCurtaBr(this.dataCompra) : '';
  }

  /** "Última compra: R$ 38,90 em 05/12 · Para João: R$ 38,00 em 01/12" */
  get dicaUltimoPreco(): string {
    const m = this.material;
    const u = m ? this.ultimos.get(m.id) : undefined;
    if (!m || !u) return '';
    const moeda = (v: number) => v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
    const dia = (iso: string | null) => iso ? new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' }) : '';
    const partes: string[] = [];
    if (u.preco !== null) partes.push(`Última compra: ${moeda(u.preco)} em ${dia(u.data)}`);
    if (u.precoVendedor !== null && this.vendedorNome.trim()) {
      partes.push(`Para ${this.vendedorNome.trim()}: ${moeda(u.precoVendedor)} em ${dia(u.dataVendedor)}`);
    }
    return partes.join(' · ');
  }

  get material(): Material | undefined {
    return this.materiais.find(m => m.id === this.materialId);
  }

  get valorItem(): number {
    const q = lerNumero(this.quantidade), p = lerNumero(this.preco);
    return q > 0 && p >= 0 ? centavos(q * p) : 0;
  }

  get total(): number {
    return centavos(this.itens.reduce((s, i) => s + i.total, 0));
  }

  get pesoTotal(): string {
    const kg = this.itens.filter(i => i.material.unidadeMedida === 'KG').reduce((s, i) => s + i.quantidade, 0);
    const un = this.itens.filter(i => i.material.unidadeMedida === 'UN').reduce((s, i) => s + i.quantidade, 0);
    return [kg > 0 ? `${qtdBr(kg)} kg` : '', un > 0 ? `${qtdBr(un)} un` : ''].filter(Boolean).join(' + ') || '0 kg';
  }

  /** O item está parcialmente preenchido (para não perder o que foi digitado ao registrar). */
  get itemPendente(): boolean {
    return !!(this.materialId || this.quantidade.trim());
  }

  aoEscolherMaterial(): void {
    this.erroItem = '';
    // O preço vem com o preço de referência e pode ser negociado
    // Sugestão: último preço pago a este vendedor; senão, o último pago; senão, o de referência
    const m = this.material;
    const u = m ? this.ultimos.get(m.id) : undefined;
    const sugerido = u?.precoVendedor != null && this.vendedorNome.trim() ? u.precoVendedor
      : u?.preco != null ? u.preco : m?.preco;
    this.preco = m ? paraCampo(sugerido) : '';
  }

  aoMudarVendedor(): void {
    const v = this.vendedores.find(x => x.nome.toLowerCase() === this.vendedorNome.trim().toLowerCase());
    if (v?.chavePix && !this.chavePix.trim()) this.chavePix = v.chavePix;
    this.carregarUltimosPrecos();
  }

  descartarRascunho(): void {
    if (!confirm('Descartar a compra que estava na tela?')) return;
    this.vendedorNome = '';
    this.chavePix = '';
    this.dataCompra = this.hoje;
    this.formaPagamento = 'PIX';
    this.statusPagamento = 'PENDENTE';
    this.observacao = '';
    this.itens = [];
    this.rascunhoRecuperado = false;
    localStorage.removeItem(CHAVE_RASCUNHO);
    this.rascunhoJson = '';
  }

  private carregarUltimosPrecos(): void {
    this.compraService.ultimosPrecos(this.vendedorNome).subscribe({
      next: lista => this.ultimos = new Map(lista.map(u => [u.materialId, u])),
      error: () => {}
    });
  }

  private esperar(ativo: boolean): void {
    clearTimeout(this.timerEspera);
    this.demorando = false;
    if (ativo) this.timerEspera = setTimeout(() => this.demorando = true, ESPERA_AVISO_MS);
  }

  private salvarRascunho(): void {
    if (this.carregando || this.registrada) return;
    if (this.itens.length === 0 && !this.vendedorNome.trim()) {
      if (this.rascunhoJson) { localStorage.removeItem(CHAVE_RASCUNHO); this.rascunhoJson = ''; }
      return;
    }
    const r: Omit<Rascunho, 'salvoEm'> = {
      vendedorNome: this.vendedorNome, chavePix: this.chavePix, dataCompra: this.dataCompra,
      formaPagamento: this.formaPagamento, statusPagamento: this.statusPagamento, observacao: this.observacao,
      itens: this.itens.map(i => ({ materialId: i.material.id, quantidade: i.quantidade, preco: i.preco }))
    };
    const json = JSON.stringify(r);
    if (json === this.rascunhoJson) return;
    this.rascunhoJson = json;
    try {
      localStorage.setItem(CHAVE_RASCUNHO, JSON.stringify({ ...r, salvoEm: new Date().toISOString() }));
    } catch { /* aparelho sem espaço ou em modo privado: segue sem rascunho */ }
  }

  private recuperarRascunho(): void {
    let r: Rascunho | null = null;
    try { r = JSON.parse(localStorage.getItem(CHAVE_RASCUNHO) || 'null'); } catch { r = null; }
    if (!r || !Array.isArray(r.itens)) return;
    const itens = r.itens
      .map(i => ({ material: this.materiais.find(m => m.id === i.materialId), quantidade: i.quantidade, preco: i.preco }))
      .filter((i): i is { material: Material; quantidade: number; preco: number } => !!i.material && i.quantidade > 0);
    if (itens.length === 0 && !r.vendedorNome) return;
    this.vendedorNome = r.vendedorNome || '';
    this.chavePix = r.chavePix || '';
    // Data fora do limite (rascunho antigo) volta para hoje
    this.dataCompra = r.dataCompra && r.dataCompra >= this.dataMinima && r.dataCompra <= this.hoje ? r.dataCompra : this.hoje;
    this.formaPagamento = r.formaPagamento || 'PIX';
    this.statusPagamento = r.statusPagamento || 'PENDENTE';
    this.observacao = r.observacao || '';
    this.itens = itens.map(i => ({ ...i, total: centavos(i.quantidade * i.preco) }));
    this.rascunhoRecuperado = true;
    if (this.vendedorNome) this.carregarUltimosPrecos();
  }

  adicionar(): boolean {
    const q = lerNumero(this.quantidade), p = lerNumero(this.preco);
    const m = this.material;
    if (!m) { this.erroItem = 'Escolha o material.'; return false; }
    if (!(q > 0)) { this.erroItem = 'Informe o peso (maior que zero).'; return false; }
    if (Math.abs(q * 100 - Math.round(q * 100)) > 1e-6) {
      this.erroItem = 'Use no máximo 2 casas decimais no peso.'; return false;
    }
    if (!(p >= 0) || this.preco.trim() === '') { this.erroItem = 'Informe o preço por ' + unidade(m.unidadeMedida) + '.'; return false; }
    this.itens.push({ material: m, quantidade: q, preco: centavos(p), total: centavos(q * centavos(p)) });
    this.materialId = null;
    this.quantidade = '';
    this.preco = '';
    this.erroItem = '';
    setTimeout(() => this.campoMaterial?.nativeElement.focus());
    return true;
  }

  remover(i: number): void {
    this.itens.splice(i, 1);
  }

  registrar(): void {
    if (this.salvando) return;
    if (this.itemPendente && !this.adicionar()) return;
    if (this.itens.length === 0) {
      this.erroItem = 'Adicione pelo menos um material.';
      return;
    }
    const req: CompraRequest = {
      vendedorNome: this.vendedorNome.trim() || undefined,
      chavePix: this.chavePix.trim() || undefined,
      dataCompra: this.dataRetroativa ? this.dataCompra : undefined,
      formaPagamento: this.formaPagamento,
      statusPagamento: this.statusPagamento,
      observacao: this.observacao.trim() || undefined,
      itens: this.itens.map(i => ({ materialId: i.material.id, quantidade: i.quantidade, precoUnitario: i.preco }))
    };
    if (this.dataCompra && (this.dataCompra < this.dataMinima || this.dataCompra > this.hoje)) {
      this.notify.error(`A data da compra precisa ser entre ${dataCurtaBr(this.dataMinima)} e hoje.`);
      return;
    }
    this.salvando = true;
    this.esperar(true);
    this.compraService.registrar(req).subscribe({
      next: c => {
        this.registrada = true;
        this.esperar(false);
        localStorage.removeItem(CHAVE_RASCUNHO);
        this.notify.success(`✓ Compra nº ${c.id} registrada`);
        this.router.navigate(['/compras', c.id], { queryParams: { nova: 1 } });
      },
      error: err => {
        this.salvando = false;
        this.esperar(false);
        this.notify.error(err.error?.mensagem
          || 'Não foi possível registrar a compra. Ela continua na tela e guardada neste aparelho: tente de novo.');
      }
    });
  }
}
