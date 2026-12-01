interface CurrencyMeta {
  symbol: string;
  decimalDigits: number;
}

const CURRENCIES: Record<string, CurrencyMeta> = {
  EUR: { symbol: "€", decimalDigits: 2 },
  USD: { symbol: "$", decimalDigits: 2 },
  GBP: { symbol: "£", decimalDigits: 2 },
  CHF: { symbol: "CHF ", decimalDigits: 2 },
  JPY: { symbol: "¥", decimalDigits: 0 },
};

const integerFormatter = new Intl.NumberFormat("en-US", {
  maximumFractionDigits: 0,
});

const decimalFormatter = new Intl.NumberFormat("en-US", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export function formatCurrencyCents(amountCents: number, currencyCode: string): string {
  const code = (currencyCode || "EUR").toUpperCase();
  const meta = CURRENCIES[code] ?? { symbol: `${code} `, decimalDigits: 2 };
  const absCents = Math.abs(Math.trunc(amountCents));

  if (meta.decimalDigits === 0) {
    const whole = Math.floor((absCents + 50) / 100);
    return `${meta.symbol}${integerFormatter.format(whole)}`;
  }

  const value = absCents / 100;
  return `${meta.symbol}${decimalFormatter.format(value)}`;
}

export function formatSignedCurrencyCents(amountCents: number, currencyCode: string): string {
  const prefix = amountCents < 0 ? "−" : amountCents > 0 ? "+" : "";
  return `${prefix}${formatCurrencyCents(amountCents, currencyCode)}`;
}
