import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://127.0.0.1:8080/api',
  // VULN-12 : clé fictive embarquée dans le bundle du navigateur.
  headers: { 'X-Lab-Key': import.meta.env.VITE_API_KEY }
});

const bearer = token => ({ headers: { Authorization: `Bearer ${token}` } });

export const register = credentials => api.post('/auth/register', credentials);
export const login = credentials => api.post('/auth/login', credentials);
export const currentAccount = token => api.get('/auth/me', bearer(token));
export const listTasks = token => api.get('/tasks', bearer(token));
export const createTask = (token, task) => api.post('/tasks', task, bearer(token));
export const updateTask = (token, task) => api.put(`/tasks/${task.id}`, task, bearer(token));
export const deleteTask = (token, id) => api.delete(`/tasks/${id}`, bearer(token));
export const searchTasks = (token, term) => api.get('/tasks/search', {
  ...bearer(token), params: { term }
});
export const listUsers = token => api.get('/admin/users', bearer(token));
export const changeUserRole = (token, user, role) =>
  api.put(`/admin/users/${user.id}/role`, { role }, bearer(token));
export const adminOverview = token => api.get('/admin/overview', bearer(token));
export const createAssignedTask = (token, task) => api.post('/admin/tasks', task, bearer(token));
export const assignTask = (token, id, username) =>
  api.put(`/admin/tasks/${id}/assign`, { username }, bearer(token));
