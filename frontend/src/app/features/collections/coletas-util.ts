import { Coleta } from '../../core/models';

/** "Rua das Flores, 123 - Centro" */
export function enderecoDe(c: Pick<Coleta, 'rua' | 'numero' | 'bairro'>): string {
  return `${c.rua}, ${c.numero} - ${c.bairro}`;
}

/** Só os dígitos do telefone, para os links de ligar e WhatsApp. */
export function digitos(telefone: string): string {
  return (telefone || '').replace(/\D/g, '');
}

/** Link do WhatsApp; acrescenta o 55 do Brasil quando o número vem só com DDD. */
export function linkWhatsApp(telefone: string): string {
  const d = digitos(telefone);
  return `https://wa.me/${d.length <= 11 ? '55' + d : d}`;
}

/** Abre o endereço no mapa (Google Maps). */
export function linkMapa(c: Pick<Coleta, 'rua' | 'numero' | 'bairro'>): string {
  return 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(enderecoDe(c));
}

/** Formata enquanto digita: (11) 98888-7777 ou (11) 3333-4444. */
export function formatarTelefone(valor: string): string {
  const d = digitos(valor).slice(0, 11);
  if (d.length <= 2) return d.length ? `(${d}` : '';
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
}
