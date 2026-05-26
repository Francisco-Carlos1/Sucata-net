export interface Usuario {
  id: number;
  nome: string;
  login: string;
  role: 'ADMIN' | 'OPERADOR';
}

export interface LoginRequest {
  login: string;
  senha: string;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  usuario: Usuario;
}

export interface Material {
  id: number;
  nome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidadeAtual: number;
  estoqueMinimo: number;
  preco: number;
  emAlerta: boolean;
  ativo: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface MaterialRequest {
  nome: string;
  unidadeMedida: 'KG' | 'UN';
  estoqueMinimo: number;
  preco: number;
}

export type TipoMovimentacao = 'ENTRADA' | 'SAIDA' | 'AJUSTE_POSITIVO' | 'AJUSTE_NEGATIVO';

export interface MovimentacaoRequest {
  materialId: number;
  tipo: TipoMovimentacao;
  quantidade: number;
  observacao?: string;
}

export interface Movimentacao {
  id: number;
  materialId: number;
  materialNome: string;
  materialUnidade: string;
  usuarioId: number;
  usuarioNome: string;
  tipo: TipoMovimentacao;
  quantidade: number;
  quantidadeAnterior: number;
  quantidadePosterior: number;
  observacao?: string;
  createdAt: string;
}

export interface DashboardData {
  totalMateriais: number;
  totalAlertas: number;
  materiaisEmAlerta: Material[];
  ultimasMovimentacoes: Movimentacao[];
  precoMedioMateriais: number;
  valorTotalEstoque: number;
}

export interface Page<T> {
  content: T[];
  totalPages: number;
  totalElements: number;
  number: number;
  size: number;
}

export interface ApiError {
  status: number;
  erro: string;
  mensagem: string;
  timestamp: string;
  campos?: { campo: string; mensagem: string }[];
}

export interface UserResponse {
  id: number;
  nome: string;
  login: string;
  email: string;
  role: 'ADMIN' | 'OPERADOR';
  ativo: boolean;
  pendente: boolean;
  createdAt: string;
}

export interface CreateUserRequest {
  nome: string;
  login: string;
  email: string;
  role: 'ADMIN' | 'OPERADOR';
}

export interface MaterialReportItem {
  materialId: number;
  materialNome: string;
  unidadeMedida: string;
  quantidade: number;
  totalEntradas: number;
  precoUnitarioAtual: number;
  valorEstimado: number;
}

export interface ReportResponse {
  periodo: 'SEMANA' | 'MES';
  dataInicio: string;
  dataFim: string;
  totalQuantidade: number;
  totalMateriais: number;
  totalMovimentacoes: number;
  valorEstimado: number;
  itens: MaterialReportItem[];
}
