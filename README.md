# PR2 · Rentabilidad del cine (1999–2025)

Visualización interactiva para estudiar la relación entre **presupuesto**, **recaudación** y **ROI**, y cómo varía la rentabilidad según **género** e **internacionalización** (idiomas y coproducción), usando datos de **TMDB**.

---

## 🚀 Ruta rápida (recomendada)

Abre la visualización directamente (sin instalar nada):

- **Visualización:** https://elohimcabezas.com/pr2/visualizacion

---

## 💻 Ruta local (opcional)

Si quieres ejecutar el proyecto en tu equipo, necesitas servirlo con un servidor local para que funcione `fetch()`.

### Opción A: Python (rápida)
Desde la carpeta del proyecto:

```bash
python -m http.server 8080
```

Luego abre:

- http://localhost:8080

### Opción B: XAMPP / Apache
Copia la carpeta del proyecto a `htdocs` y accede desde el navegador.

---

## 📦 Contenido del repositorio

- **Web**: HTML/CSS/JS + Plotly + Bootstrap  
- **Datos procesados**: JSON listos para carga rápida  
- **Pipeline Java**: extracción/enriquecimiento *(sin tokens ni credenciales)*  
- **Documentación**: notas del proyecto + licencia

> Nota: No es necesario incluir el workspace completo de Eclipse. Basta con el código fuente Java (proyecto “limpio” sin credenciales).

---

## 🧠 Qué se analiza

- Evolución temporal (1999–2026) de estrenos y rendimiento
- Relación **inversión → resultado** (budget vs revenue)
- **ROI** y distribución por géneros
- Impacto de **idiomas** y **coproducción** en la rentabilidad
- Comparación entre popularidad, votos e ingresos

---

## 🛠️ Tecnologías

- HTML + CSS (Bootstrap)
- JavaScript + Plotly
- JSON (datos procesados)
- Java (pipeline de preparación de datos)

---

## 📜 Licencia

Este repositorio se distribuye bajo la licencia indicada en `LICENSE`.

---

## ✅ Atribución (TMDB)

This product uses the TMDB API but is not endorsed or certified by TMDB.
