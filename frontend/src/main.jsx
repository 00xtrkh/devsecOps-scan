import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import axios from 'axios';
import { orderBy } from 'lodash';
import './style.css';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://127.0.0.1:8080/api',
  // VULN-12 : clé fictive embarquée dans le bundle du navigateur.
  headers: { 'X-Lab-Key': import.meta.env.VITE_API_KEY }
});

function App() {
  const [session, setSession] = useState(null);
  const [mode, setMode] = useState('login');
  const [credentials, setCredentials] = useState({ username: '', password: '' });
  const [tasks, setTasks] = useState([]);
  const [users, setUsers] = useState([]);
  const [draft, setDraft] = useState({ title: '', description: '', status: 'TODO' });
  const [edit, setEdit] = useState(null);
  const [search, setSearch] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const withAuth = account => ({ auth: { username: account.username, password: account.password } });

  async function refresh(account = session) {
    if (!account) return;
    try {
      const result = await api.get('/tasks', withAuth(account));
      setTasks(orderBy(result.data, ['id'], ['desc']));
      if (account.role === 'ADMIN') {
        const members = await api.get('/admin/users', withAuth(account));
        setUsers(members.data);
      }
      setError('');
    } catch {
      setError('Impossible de charger les données. Vérifiez votre session et l’API locale.');
    }
  }

  useEffect(() => { if (session) refresh(session); }, [session]);

  async function authenticate(event) {
    event.preventDefault();
    setError('');
    setNotice('');
    try {
      if (mode === 'register') {
        await api.post('/auth/register', credentials);
      }
      const result = await api.get('/auth/me', withAuth(credentials));
      setSession({ ...result.data, password: credentials.password });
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
      await api.post('/tasks', draft, withAuth(session));
      setDraft({ title: '', description: '', status: 'TODO' });
      setNotice('Tâche ajoutée.');
      await refresh();
    } catch {
      setError('Création impossible.');
    }
  }

  async function save(task) {
    try {
      await api.put(`/tasks/${task.id}`, task, withAuth(session));
      setEdit(null);
      setNotice('Tâche modifiée.');
      await refresh();
    } catch {
      setError('Modification impossible.');
    }
  }

  async function remove(id) {
    try {
      await api.delete(`/tasks/${id}`, withAuth(session));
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
      const result = await api.get('/tasks/search', {
        ...withAuth(session),
        params: { term: search }
      });
      setTasks(orderBy(result.data, ['id'], ['desc']));
      setError('');
    } catch {
      setError('Recherche impossible.');
    }
  }

  async function changeRole(user) {
    const role = user.role === 'ADMIN' ? 'USER' : 'ADMIN';
    try {
      await api.put(`/admin/users/${user.id}/role`, { role }, withAuth(session));
      if (user.id === session.id) setSession({ ...session, role });
      else await refresh();
    } catch {
      setError('Changement de rôle impossible.');
    }
  }

  function logout() {
    setSession(null);
    setTasks([]);
    setUsers([]);
    setError('');
    setNotice('');
  }

  if (!session) return <main className="auth-layout">
    <header>
      <span className="brand">TASKS<span>LAB</span></span>
      <span className="lab-pill">Labo local · Vulnérable</span>
    </header>
    <section className="auth-card">
      <p className="eyebrow">Espace de travail</p>
      <h1>{mode === 'login' ? 'Bienvenue' : 'Créer un compte'}</h1>
      <p>Organisez vos tâches et retrouvez votre équipe.</p>
      <form onSubmit={authenticate}>
        <label>Identifiant
          <input required autoComplete="username" value={credentials.username}
            onChange={event => setCredentials({ ...credentials, username: event.target.value })} />
        </label>
        <label>Mot de passe
          <input required type="password" minLength={mode === 'register' ? 8 : undefined}
            autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
            value={credentials.password}
            onChange={event => setCredentials({ ...credentials, password: event.target.value })} />
        </label>
        <button type="submit">{mode === 'login' ? 'Se connecter' : 'Créer mon compte'}</button>
      </form>
      {error && <p role="alert" className="error">{error}</p>}
      <button className="link-button" type="button" onClick={() => {
        setMode(mode === 'login' ? 'register' : 'login');
        setError('');
      }}>{mode === 'login' ? 'Pas de compte ? Inscrivez-vous' : 'Déjà inscrit ? Connectez-vous'}</button>
    </section>
    <p className="disclaimer">Application volontairement vulnérable — laboratoire uniquement. N’utilisez aucun vrai mot de passe.</p>
  </main>;

  return <main className="app-layout">
    <header>
      <span className="brand">TASKS<span>LAB</span></span>
      <div className="header-right">
        <span className="lab-pill">{session.role}</span>
        <span>{session.username}</span>
        <button className="secondary" onClick={logout}>Déconnexion</button>
      </div>
    </header>
    <div className="content">
      <p className="eyebrow">Tableau de bord / {session.role === 'ADMIN' ? 'Administration' : 'Mes tâches'}</p>
      <h1>{session.role === 'ADMIN' ? 'Toutes les tâches' : 'Mes tâches'}</h1>
      <p className="muted">Créez, modifiez et suivez l’avancement de votre travail.</p>
      <div className="columns">
        <section className="panel">
          <h2>Nouvelle tâche</h2>
          <form onSubmit={add}>
            <label>Titre
              <input value={draft.title} onChange={event => setDraft({ ...draft, title: event.target.value })} />
            </label>
            <label>Description
              <textarea rows="4" value={draft.description}
                onChange={event => setDraft({ ...draft, description: event.target.value })} />
            </label>
            <button type="submit">Ajouter la tâche</button>
          </form>
          <p className="muted small">L’absence de validation des tâches est volontaire dans ce labo.</p>
        </section>
        <section className="panel task-panel">
          <div className="section-heading"><h2>Tâches ({tasks.length})</h2>
            <button className="secondary" onClick={() => refresh()}>Actualiser</button>
          </div>
          <form className="search-row" onSubmit={find}>
            <input aria-label="Rechercher une tâche" placeholder="Rechercher un titre" value={search}
              onChange={event => setSearch(event.target.value)} />
            <button type="submit">Rechercher</button>
            <button className="secondary" type="button" onClick={() => { setSearch(''); refresh(); }}>Effacer</button>
          </form>
          {tasks.length === 0 && <p className="empty">Aucune tâche à afficher.</p>}
          <ul className="task-list">{tasks.map(task => <li key={task.id}>
            {edit?.id === task.id ? <div className="edit-form">
              <input aria-label="Titre modifié" value={edit.title || ''}
                onChange={event => setEdit({ ...edit, title: event.target.value })} />
              <textarea aria-label="Description modifiée" value={edit.description || ''}
                onChange={event => setEdit({ ...edit, description: event.target.value })} />
              <select aria-label="Statut modifié" value={edit.status || 'TODO'}
                onChange={event => setEdit({ ...edit, status: event.target.value })}>
                <option value="TODO">À faire</option><option value="IN_PROGRESS">En cours</option>
                <option value="DONE">Terminé</option>
              </select>
              <div className="actions"><button onClick={() => save(edit)}>Enregistrer</button>
                <button className="secondary" onClick={() => setEdit(null)}>Annuler</button></div>
            </div> : <>
              <div className="section-heading"><strong>{task.title || '(Sans titre)'}</strong>
                <span className="status">{task.status || 'Aucun statut'}</span></div>
              {session.role === 'ADMIN' && <p className="muted small">Propriétaire : {task.ownerUsername}</p>}
              {/* VULN-13 : description HTML non filtrée (XSS stockée). */}
              <div className="description" dangerouslySetInnerHTML={{ __html: task.description || '' }} />
              <div className="actions"><button className="secondary" onClick={() => setEdit({ ...task })}>Modifier</button>
                <button className="danger" onClick={() => remove(task.id)}>Supprimer</button></div>
            </>}
          </li>)}</ul>
        </section>
      </div>
      {session.role === 'ADMIN' && <section className="panel users-panel">
        <h2>Utilisateurs ({users.length})</h2>
        <ul className="user-list">{users.map(user => <li key={user.id}>
          <span>{user.username}</span><span className="status">{user.role}</span>
          <button className="secondary" onClick={() => changeRole(user)}>
            {user.role === 'ADMIN' ? 'Rendre utilisateur' : 'Rendre admin'}
          </button>
        </li>)}</ul>
      </section>}
      {error && <p role="alert" className="error">{error}</p>}
      {notice && <p role="status" className="notice">{notice}</p>}
      <p className="disclaimer">Application vulnérable — laboratoire local uniquement. Aucun identifiant réel.</p>
    </div>
  </main>;
}

createRoot(document.getElementById('root')).render(<App />);
