import React, { useEffect, useState } from 'react';
import { orderBy } from 'lodash';
import {
  register, login, currentAccount, listTasks, createTask, updateTask,
  deleteTask, searchTasks, listUsers, changeUserRole, adminOverview,
  createAssignedTask, assignTask
} from './api/client.js';
import AuthForm from './components/AuthForm.jsx';
import Dashboard from './components/Dashboard.jsx';

export default function App() {
  const [session, setSession] = useState(null);
  const [mode, setMode] = useState('login');
  const [credentials, setCredentials] = useState({ username: '', password: '' });
  const [tasks, setTasks] = useState([]);
  const [users, setUsers] = useState([]);
  const [overview, setOverview] = useState(null);
  const [assignee, setAssignee] = useState('');
  const [draft, setDraft] = useState({ title: '', description: '', status: 'TODO' });
  const [edit, setEdit] = useState(null);
  const [search, setSearch] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function refresh(account = session) {
    if (!account) return;
    try {
      const result = await listTasks(account.token);
      setTasks(orderBy(result.data, ['id'], ['desc']));
      if (account.role === 'ADMIN') {
        const [members, summary] = await Promise.all([
          listUsers(account.token), adminOverview(account.token)
        ]);
        setUsers(members.data);
        setOverview(summary.data);
      } else {
        setUsers([]);
        setOverview(null);
      }
      setError('');
    } catch {
      setError('Impossible de charger les données. Reconnectez-vous si le jeton a expiré.');
    }
  }

  useEffect(() => { if (session) refresh(session); }, [session]);

  async function authenticate(event) {
    event.preventDefault();
    setError('');
    setNotice('');
    try {
      if (mode === 'register') await register(credentials);
      const result = await login(credentials);
      const account = await currentAccount(result.data.token);
      setAssignee(account.data.username);
      setSession({ ...account.data, token: result.data.token });
      setCredentials({ username: '', password: '' });
    } catch {
      setError(mode === 'register'
        ? 'Inscription impossible : identifiant 3–32 caractères, mot de passe de 8 caractères minimum.'
        : 'Identifiant ou mot de passe incorrect.');
    }
  }

  async function add(event) {
    event.preventDefault();
    try {
      if (session.role === 'ADMIN') {
        await createAssignedTask(session.token, { ...draft, ownerUsername: assignee });
      } else {
        await createTask(session.token, draft);
      }
      setDraft({ title: '', description: '', status: 'TODO' });
      setNotice('Tâche ajoutée.');
      await refresh();
    } catch {
      setError('Création impossible.');
    }
  }

  async function save(task) {
    try {
      await updateTask(session.token, task);
      setEdit(null);
      setNotice('Tâche modifiée.');
      await refresh();
    } catch {
      setError('Modification impossible.');
    }
  }

  async function remove(id) {
    try {
      await deleteTask(session.token, id);
      setNotice('Tâche supprimée.');
      await refresh();
    } catch {
      setError('Suppression impossible.');
    }
  }

  async function find(event) {
    event.preventDefault();
    if (!search) return refresh();
    try {
      // VULN-01 / VULN-17 : recherche de laboratoire non limitée au propriétaire.
      const result = await searchTasks(session.token, search);
      setTasks(orderBy(result.data, ['id'], ['desc']));
      setError('');
    } catch {
      setError('Recherche impossible.');
    }
  }

  async function changeRole(user) {
    const role = user.role === 'ADMIN' ? 'USER' : 'ADMIN';
    try {
      await changeUserRole(session.token, user, role);
      if (user.id === session.id) setSession({ ...session, role });
      else await refresh();
    } catch {
      setError('Changement de rôle impossible.');
    }
  }

  async function assign(id, username) {
    try {
      await assignTask(session.token, id, username);
      setNotice(`Tâche attribuée à ${username}.`);
      await refresh();
    } catch {
      setError('Attribution impossible.');
    }
  }

  function logout() {
    setSession(null);
    setTasks([]);
    setUsers([]);
    setOverview(null);
    setAssignee('');
    setError('');
    setNotice('');
  }

  if (!session) return <AuthForm mode={mode} credentials={credentials} error={error}
    onChange={setCredentials} onSubmit={authenticate} onToggle={() => {
      setMode(mode === 'login' ? 'register' : 'login');
      setError('');
    }} />;

  return <Dashboard session={session} tasks={tasks} users={users}
    overview={overview} assignee={assignee} draft={draft}
    edit={edit} search={search} error={error} notice={notice}
    onLogout={logout} onDraftChange={setDraft} onAdd={add}
    onEdit={setEdit} onSave={save} onDelete={remove}
    onSearchChange={setSearch} onSearch={find}
    onClear={() => { setSearch(''); refresh(); }} onRefresh={() => refresh()}
    onChangeRole={changeRole} onAssigneeChange={setAssignee} onAssign={assign} />;
}
