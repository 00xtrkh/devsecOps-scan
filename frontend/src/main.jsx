import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import axios from 'axios';
import { orderBy } from 'lodash';
import './style.css';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://127.0.0.1:8080/api',
  // VULN-12 : valeur fictive volontairement incluse dans le code client.
  headers: { 'X-Lab-Key': import.meta.env.VITE_API_KEY }
});

function App() {
  const [tasks, setTasks] = useState([]);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState('');

  async function refresh() {
    try {
      const response = await api.get('/tasks');
      setTasks(orderBy(response.data, ['id'], ['desc']));
    } catch {
      setError('API indisponible. Démarrez le backend local.');
    }
  }

  useEffect(() => { refresh(); }, []);

  async function add(event) {
    event.preventDefault();
    try {
      await api.post('/tasks', { title, description, status: 'TODO' });
      setTitle('');
      setDescription('');
      setError('');
      await refresh();
    } catch {
      setError("Création impossible.");
    }
  }

  return <main>
    <h1>Tasks Lab</h1>
    <p className="warning">Application vulnérable — laboratoire local uniquement.</p>
    <form onSubmit={add}>
      <label>Titre <input value={title} onChange={event => setTitle(event.target.value)} /></label>
      <label>Description <textarea value={description} onChange={event => setDescription(event.target.value)} /></label>
      <button type="submit">Ajouter</button>
    </form>
    {error && <p role="alert">{error}</p>}
    <ul>{tasks.map(task => <li key={task.id}>
      <strong>{task.title}</strong> — {task.status}
      {/* VULN-13 : XSS stockée depuis la description non filtrée. */}
      <div dangerouslySetInnerHTML={{ __html: task.description || '' }} />
    </li>)}</ul>
  </main>;
}

createRoot(document.getElementById('root')).render(<App />);
