package main

import (
	"compress/gzip"
	"io"
	"log"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

type gzipResponseWriter struct {
	http.ResponseWriter
	Writer io.Writer
}

func (w *gzipResponseWriter) Write(b []byte) (int, error) {
	return w.Writer.Write(b)
}

func gzipHandler(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		// Range requests must stay uncompressed so byte offsets remain valid.
		if !strings.Contains(r.Header.Get("Accept-Encoding"), "gzip") ||
			r.Header.Get("Range") != "" {
			next.ServeHTTP(w, r)
			return
		}

		w.Header().Set("Content-Encoding", "gzip")
		gz := gzip.NewWriter(w)
		defer gz.Close()

		gzWriter := &gzipResponseWriter{ResponseWriter: w, Writer: gz}
		next.ServeHTTP(gzWriter, r)
	})
}

// envDir returns the environment override for a directory, falling back to the
// default relative path. This keeps local development paths unchanged while
// allowing the container to mount directories at absolute locations.
func envDir(key, fallback string) string {
	if value := strings.TrimSpace(os.Getenv(key)); value != "" {
		return value
	}
	return fallback
}

func main() {
	serverDir, err := os.Getwd()
	if err != nil {
		log.Fatal("Failed to get working directory:", err)
	}

	dataDir := envDir("DATA_DIR", filepath.Join(serverDir, "..", "server", "data"))
	apkDir := envDir("APK_DIR", filepath.Join(serverDir, "..", "server", "apk"))
	miniprogramsDir := envDir("MINIPROGRAMS_DIR", filepath.Join(serverDir, "..", "server", "miniprograms"))
	staticRoot := envDir("STATIC_ROOT", filepath.Join(serverDir, ".."))

	cache := NewCache(60 * time.Second)
	handlerConfig := NewHandlerConfig(dataDir, apkDir, miniprogramsDir, cache)

	mux := http.NewServeMux()

	mux.HandleFunc("/api/download_apk", handlerConfig.downloadApkHandler)
	mux.HandleFunc("/api/download_apk/{filename}", handlerConfig.downloadApkFileHandler)
	mux.HandleFunc("/api/outdate-test/markdown", handlerConfig.listMarkdownHandler)
	mux.HandleFunc("/api/outdate-test/markdown/{filename}", handlerConfig.getMarkdownFileHandler)
	mux.HandleFunc("/api/miniprograms", handlerConfig.listMiniProgramsHandler)
	mux.HandleFunc("/api/miniprograms/_sdk/{path...}", handlerConfig.serveSdkFileHandler)
	mux.HandleFunc("/api/miniprograms/{id}/{path...}", handlerConfig.serveMiniProgramFileHandler)
	mux.HandleFunc("/api/miniprograms/{id}", handlerConfig.serveMiniProgramFileHandler)

	// Dedicated health endpoint for container orchestration.
	mux.HandleFunc("/api/health", func(w http.ResponseWriter, r *http.Request) {
		sendJSON(w, http.StatusOK, map[string]interface{}{"success": true, "status": "ok"})
	})

	fileServer := http.FileServer(http.Dir(staticRoot))
	financeProxy, proxyErr := newFinanceProxy(envDir("FINANCE_API_BASE_URL", "http://127.0.0.1:3010"))
	if proxyErr != nil {
		log.Printf("Finance API proxy disabled: %v", proxyErr)
		financeProxy = nil
	}

	mux.Handle("/", http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if financeProxy != nil && matchesFinanceProxy(r.URL.Path) {
			financeProxy.ServeHTTP(w, r)
			return
		}
		if strings.HasSuffix(r.URL.Path, ".flac") {
			w.Header().Set("Content-Type", "audio/flac")
		}
		fileServer.ServeHTTP(w, r)
	}))

	port := os.Getenv("PORT")
	if port == "" {
		port = "3002"
	}

	wrappedHandler := gzipHandler(mux)

	log.Printf("Server started, accessible at: http://0.0.0.0:%s", port)
	log.Printf("Local access: http://localhost:%s", port)
	log.Printf("Mini-programs directory: %s", miniprogramsDir)
	if financeProxy != nil {
		log.Printf("Finance API proxy: %s", envDir("FINANCE_API_BASE_URL", "http://127.0.0.1:3010"))
	}

	log.Fatal(http.ListenAndServe("0.0.0.0:"+port, wrappedHandler))
}
