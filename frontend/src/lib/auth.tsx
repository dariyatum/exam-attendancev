"use client";
import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { api, getToken, setToken } from "./api";
import type { Settings, User } from "./types";

interface AuthState {
  user: User | null; settings: Settings | null; loading: boolean;
  login: (username: string, password: string) => Promise<User>;
  logout: () => void; refresh: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [settings, setSettings] = useState<Settings | null>(null);
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    if (!getToken()) { setUser(null); setLoading(false); return; }
    try {
      const [me, s] = await Promise.all([api<User>("/api/me"), api<Settings>("/api/settings")]);
      setUser(me); setSettings(s);
    } catch { setUser(null); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  const login = async (username: string, password: string) => {
    const r = await api<{ token: string; user: User }>("/api/auth/login", { body: { username, password } });
    setToken(r.token);
    setUser(r.user);
    api<Settings>("/api/settings").then(setSettings).catch(() => {});
    return r.user;
  };

  const logout = () => { setToken(null); setUser(null); location.href = "/login"; };

  return <AuthContext.Provider value={{ user, settings, loading, login, logout, refresh }}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const c = useContext(AuthContext);
  if (!c) throw new Error("useAuth must be used inside AuthProvider");
  return c;
}
