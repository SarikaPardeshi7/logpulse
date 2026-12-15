import { createContext, useContext, useEffect, useState } from 'react';
import { api, setToken, setUnauthorizedHandler } from './api.js';

const AuthContext = createContext(null);

function loadUser() {
  try {
    const raw = sessionStorage.getItem('user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(loadUser);

  const logout = () => {
    setToken(null);
    sessionStorage.removeItem('user');
    setUser(null);
  };

  // If any request gets a 401, the token has expired or is invalid, so log out.
  useEffect(() => {
    setUnauthorizedHandler(logout);
  }, []);

  const login = async (username, password) => {
    const data = await api.login(username, password);
    setToken(data.token);
    const loggedIn = { username, roles: data.roles };
    sessionStorage.setItem('user', JSON.stringify(loggedIn));
    setUser(loggedIn);
  };

  const isAdmin = !!user && user.roles.includes('ADMIN');

  return (
    <AuthContext.Provider value={{ user, isAdmin, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}