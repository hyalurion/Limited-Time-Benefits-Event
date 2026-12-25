package main

import (
	"encoding/json"
	"net/http"
	"os"
	"path"
	"path/filepath"
	"sort"
	"strings"
)

// MiniProgramManifest describes a hosted web mini-program. It is read from the
// manifest.json file at the root of each mini-program directory.
type MiniProgramManifest struct {
	ID          string   `json:"id"`
	Name        string   `json:"name"`
	Description string   `json:"description"`
	Version     string   `json:"version"`
	Entry       string   `json:"entry"`
	Icon        string   `json:"icon,omitempty"`
	Category    string   `json:"category,omitempty"`
	Author      string   `json:"author,omitempty"`
	Permissions []string `json:"permissions,omitempty"`
}

// Reserved directory names are internal assets shared by all mini-programs and
// must never be listed as user-facing mini-programs.
func isReservedMiniProgramDir(name string) bool {
	return strings.HasPrefix(name, "_") || strings.HasPrefix(name, ".") || name == "sdk"
}

// listMiniProgramsHandler returns the manifests of every valid mini-program
// directory under h.miniprogramsDir, sorted by id.
func (h *HandlerConfig) listMiniProgramsHandler(w http.ResponseWriter, r *http.Request) {
	entries, err := os.ReadDir(h.miniprogramsDir)
	if err != nil {
		sendError(w, http.StatusInternalServerError, "Failed to read mini-programs directory")
		return
	}

	manifests := make([]MiniProgramManifest, 0, len(entries))
	for _, entry := range entries {
		if !entry.IsDir() || isReservedMiniProgramDir(entry.Name()) {
			continue
		}
		manifestPath := filepath.Join(h.miniprogramsDir, entry.Name(), "manifest.json")
		content, err := os.ReadFile(manifestPath)
		if err != nil {
			continue
		}
		var manifest MiniProgramManifest
		if err := json.Unmarshal(content, &manifest); err != nil {
			continue
		}
		if manifest.ID == "" {
			manifest.ID = entry.Name()
		}
		if manifest.Entry == "" {
			manifest.Entry = "index.html"
		}
		manifests = append(manifests, manifest)
	}

	sort.Slice(manifests, func(i, j int) bool {
		return manifests[i].ID < manifests[j].ID
	})

	sendJSON(w, http.StatusOK, map[string]interface{}{
		"success": true,
		"data":    manifests,
	})
}

// serveMiniProgramFileHandler serves a static file inside a mini-program's
// sandbox directory. Both the id and the file path are validated against
// directory traversal and symlink escapes.
func (h *HandlerConfig) serveMiniProgramFileHandler(w http.ResponseWriter, r *http.Request) {
	h.serveSandboxFile(w, r, r.PathValue("id"), r.PathValue("path"), true)
}

// serveSdkFileHandler serves the shared bridge.js and other SDK assets.
func (h *HandlerConfig) serveSdkFileHandler(w http.ResponseWriter, r *http.Request) {
	h.serveSandboxFile(w, r, "_sdk", r.PathValue("path"), false)
}

func (h *HandlerConfig) serveSandboxFile(w http.ResponseWriter, r *http.Request, id, relPath string, rejectReserved bool) {
	if id == "" || strings.Contains(id, "/") || strings.Contains(id, "\\") ||
		id == "." || id == ".." || (rejectReserved && isReservedMiniProgramDir(id)) {
		http.NotFound(w, r)
		return
	}
	if relPath == "" {
		relPath = "index.html"
	}

	// Clean using forward slashes so the same check works on Windows and Linux.
	cleanRel := path.Clean("/" + strings.ReplaceAll(relPath, "\\", "/"))
	cleanRel = strings.TrimPrefix(cleanRel, "/")
	if cleanRel == "" || cleanRel == "." || strings.HasPrefix(cleanRel, "../") {
		http.NotFound(w, r)
		return
	}

	programDir := filepath.Join(h.miniprogramsDir, id)
	filePath := filepath.Join(programDir, filepath.FromSlash(cleanRel))

	// Reject symlinks that resolve outside the mini-program directory.
	resolvedRoot, err := filepath.EvalSymlinks(programDir)
	if err != nil {
		http.NotFound(w, r)
		return
	}
	resolvedFile, err := filepath.EvalSymlinks(filePath)
	if err != nil {
		http.NotFound(w, r)
		return
	}
	rel, err := filepath.Rel(resolvedRoot, resolvedFile)
	if err != nil || rel == ".." || strings.HasPrefix(rel, ".."+string(filepath.Separator)) {
		http.NotFound(w, r)
		return
	}

	info, err := os.Stat(resolvedFile)
	if err != nil || info.IsDir() {
		http.NotFound(w, r)
		return
	}
	file, err := os.Open(resolvedFile)
	if err != nil {
		http.NotFound(w, r)
		return
	}
	defer file.Close()

	w.Header().Set("Content-Type", mimeTypeForFile(resolvedFile))
	w.Header().Set("Cache-Control", "no-cache")
	w.Header().Set("X-Content-Type-Options", "nosniff")
	http.ServeContent(w, r, filepath.Base(resolvedFile), info.ModTime(), file)
}

func mimeTypeForFile(filePath string) string {
	switch strings.ToLower(filepath.Ext(filePath)) {
	case ".html", ".htm":
		return "text/html; charset=utf-8"
	case ".js", ".mjs":
		return "application/javascript; charset=utf-8"
	case ".css":
		return "text/css; charset=utf-8"
	case ".json", ".webmanifest":
		return "application/json; charset=utf-8"
	case ".svg":
		return "image/svg+xml"
	case ".wasm":
		return "application/wasm"
	case ".png":
		return "image/png"
	case ".jpg", ".jpeg":
		return "image/jpeg"
	case ".webp":
		return "image/webp"
	case ".gif":
		return "image/gif"
	case ".ico":
		return "image/x-icon"
	case ".woff2":
		return "font/woff2"
	case ".txt", ".md":
		return "text/plain; charset=utf-8"
	default:
		return "application/octet-stream"
	}
}
