import { afterEach, describe, expect, it, vi } from "vitest";
import { ApiError, fileNameFrom, get, post, setCurrentUser } from "./api";

function mockFetch(status: number, body: string, headers: Record<string, string> = {}) {
  const fetchMock = vi.fn().mockImplementation(() => Promise.resolve(new Response(body, { status, headers })));
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

async function failureOf(promise: Promise<unknown>): Promise<ApiError> {
  try {
    await promise;
  } catch (error) {
    return error as ApiError;
  }
  throw new Error("Une erreur était attendue");
}

afterEach(() => {
  vi.unstubAllGlobals();
  setCurrentUser("");
});

describe("api", () => {
  it("returns the parsed JSON body", async () => {
    const fetchMock = mockFetch(200, JSON.stringify([{ id: 1 }]));
    await expect(get<{ id: number }[]>("/core/products")).resolves.toEqual([{ id: 1 }]);
    expect(fetchMock).toHaveBeenCalledWith("/api/core/products", expect.objectContaining({ method: "GET" }));
  });

  it("turns a service error into an ApiError with its violations and request id", async () => {
    mockFetch(
      400,
      JSON.stringify({
        status: 400,
        message: "Données invalides",
        violations: [{ field: "quantity", message: "La quantité doit être strictement positive" }],
        requestId: "abc-123",
      }),
    );
    const failure = await failureOf(post("/core/stock/exits", { quantity: -1 }));
    expect(failure).toBeInstanceOf(ApiError);
    expect(failure.status).toBe(400);
    expect(failure.violations[0].field).toBe("quantity");
    expect(failure.requestId).toBe("abc-123");
  });

  it("reports an unreachable server in a readable way", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));
    const failure = await failureOf(get("/core/products"));
    expect(failure).toBeInstanceOf(ApiError);
    expect(failure.status).toBe(0);
    expect(failure.message).toContain("injoignable");
  });

  it("sends the user name as X-User, stripped of unsafe characters", async () => {
    const fetchMock = mockFetch(200, "[]");
    setCurrentUser("  Léa Martin ");
    await get("/core/products");
    const headers = fetchMock.mock.calls[0][1].headers as Record<string, string>;
    expect(headers["X-User"]).toBe("La Martin");
  });

  it("sends JSON only when there is a body", async () => {
    const fetchMock = mockFetch(201, "{}");
    await post("/analytics/snapshots/refresh");
    expect((fetchMock.mock.calls[0][1].headers as Record<string, string>)["Content-Type"]).toBeUndefined();
    await post("/core/categories", { name: "A" });
    expect((fetchMock.mock.calls[1][1].headers as Record<string, string>)["Content-Type"]).toBe("application/json");
  });

  it("reads the file name of a download", () => {
    expect(fileNameFrom('attachment; filename="rapport.csv"', "x.csv")).toBe("rapport.csv");
    expect(fileNameFrom(null, "x.csv")).toBe("x.csv");
  });
});
