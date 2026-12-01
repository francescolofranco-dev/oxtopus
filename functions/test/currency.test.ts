import { describe, expect, it } from "vitest";
import { formatCurrencyCents, formatSignedCurrencyCents } from "../src/utils/currency";

describe("formatCurrencyCents", () => {
  it("formats EUR, USD, GBP, CHF with 2 decimals", () => {
    expect(formatCurrencyCents(1250, "EUR")).toBe("€12.50");
    expect(formatCurrencyCents(123456, "USD")).toBe("$1,234.56");
    expect(formatCurrencyCents(99, "GBP")).toBe("£0.99");
    expect(formatCurrencyCents(5000, "CHF")).toBe("CHF 50.00");
  });

  it("formats JPY with 0 decimal digits and half-up rounding from cents", () => {
    expect(formatCurrencyCents(125000, "JPY")).toBe("¥1,250");
    expect(formatCurrencyCents(125050, "JPY")).toBe("¥1,251");
  });

  it("formats signed values with true minus sign U+2212", () => {
    expect(formatSignedCurrencyCents(-2450, "EUR")).toBe("−€24.50");
    expect(formatSignedCurrencyCents(2450, "EUR")).toBe("+€24.50");
    expect(formatSignedCurrencyCents(0, "EUR")).toBe("€0.00");
  });
});
