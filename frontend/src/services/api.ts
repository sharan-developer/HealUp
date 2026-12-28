import axios from "axios";
export const api = axios.create({ baseURL: "/api", timeout: 20000 });
api.interceptors.request.use(async (c) => {
  if (c.method !== "get")
    c.headers["X-XSRF-TOKEN"] = (await axios.get("/api/auth/csrf")).data.token;
  return c;
});
export const get = async (path: string, params?: object) =>
  (await api.get(path, { params })).data.data;
export const problem = (e) =>
  e.response?.data?.message ||
  (e.response?.status === 403
    ? "Access denied. Refresh and try again."
    : "Unable to reach the service. Please try again.");
