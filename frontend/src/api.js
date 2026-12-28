const API_BASE = (import.meta.env.VITE_API_BASE_URL || "").replace(/\/$/, "");
let csrfToken;

function backendUrl(path) {
  return path.startsWith("/api") || path.startsWith("/ws")
    ? `${API_BASE}${path}`
    : path;
}

function normalizeBackendUrls(value) {
  if (Array.isArray(value)) return value.map(normalizeBackendUrls);
  if (!value || typeof value !== "object") return value;
  return Object.fromEntries(Object.entries(value).map(([key, item]) => [
    key,
    typeof item === "string" && item.startsWith("/api")
      ? `${API_BASE}${item}`
      : normalizeBackendUrls(item),
  ]));
}

async function request(path, options = {}) {
  const method = options.method ?? "GET";
  const headers = { ...options.headers };
  if (options.body && !(options.body instanceof FormData)) {
    headers["Content-Type"] = "application/json";
  }

  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    if (!csrfToken) {
      const csrf = await fetch(backendUrl("/api/auth/csrf"), { credentials: "include" });
      if (!csrf.ok) throw new Error("Güvenlik anahtarı alınamadı.");
      csrfToken = (await csrf.json()).token;
    }
    headers["X-XSRF-TOKEN"] = csrfToken;
  }

  const response = await fetch(backendUrl(path), {
    ...options,
    method,
    headers,
    credentials: "include",
  });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    if (path === "/api/auth/login" && response.status === 401) {
      throw new Error("Kullanıcı adı veya parola hatalı. Bilgilerini kontrol edip tekrar dene.");
    }
    if (path === "/api/auth/me" && response.status === 401) {
      throw new Error("Oturumun sona ermiş. Devam etmek için yeniden giriş yap.");
    }
    const message = body.detail
      ?? body.message
      ?? (body.error ? `İstek tamamlanamadı: ${body.error}` : "İstek tamamlanamadı. Lütfen tekrar dene.");
    throw new Error(message);
  }
  if (response.status === 204) return null;
  return normalizeBackendUrls(await response.json());
}

export const api = {
  get: (path) => request(path),
  registerStart: (registration) => {
    const body = new FormData();
    body.append("username", registration.username);
    body.append("password", registration.password);
    body.append("email", registration.email);
    body.append("companyName", registration.companyName);
    if (registration.companyAddress) body.append("companyAddress", registration.companyAddress);
    if (registration.companyLogo) body.append("companyLogo", registration.companyLogo);
    return request("/api/auth/register/start", { method: "POST", body });
  },
  registerVerify: (email, code) =>
    request("/api/auth/register/verify", {
      method: "POST",
      body: JSON.stringify({ email, code }),
    }),
  getMessages: async (chatId, beforeId) => {
    const query = beforeId ? `?beforeId=${encodeURIComponent(beforeId)}` : "";
    const result = await request(`/api/chats/${chatId}/messages${query}`);
    if (Array.isArray(result)) {
      return { messages: result, hasMore: false, nextBeforeId: null };
    }
    if (!Array.isArray(result?.messages)) {
      throw new Error("Mesaj geçmişi beklenen biçimde alınamadı. Sayfayı yenileyip tekrar dene.");
    }
    return result;
  },
  post: (path, body = {}) =>
    request(path, { method: "POST", body: JSON.stringify(body) }),
  markChatRead: (chatId) => request(`/api/chats/${chatId}/read`, { method: "POST" }),
  upload: (path, file, caption) => {
    const body = new FormData();
    body.append("file", file);
    body.append("caption", caption);
    return request(path, { method: "POST", body });
  },
  uploadFile: (path, file) => {
    const body = new FormData();
    body.append("file", file);
    return request(path, { method: "POST", body });
  },
  updateProfile: (displayName, avatar) => {
    const body = new FormData();
    body.append("displayName", displayName);
    if (avatar) body.append("avatar", avatar);
    return request("/api/auth/profile", { method: "POST", body });
  },
};
