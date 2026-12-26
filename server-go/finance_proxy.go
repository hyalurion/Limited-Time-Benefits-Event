package main

import (
	"fmt"
	"log"
	"net"
	"net/http"
	"net/http/httputil"
	"net/url"
	"strings"
	"time"
)

// financeProxyPrefixes lists the API prefixes owned by the Home Finance Tracker
// backend. Forwarding them keeps mini-program requests same-origin with the
// static host (/api/miniprograms/<id>/index.html), so both the native HTTP
// proxy and WebView fetch work without CORS or extra client configuration.
var financeProxyPrefixes = []string{
	"/api/expenses",
	"/api/members",
	"/api/export/",
	"/api/import/",
}

func matchesFinanceProxy(path string) bool {
	for _, prefix := range financeProxyPrefixes {
		if path == prefix || strings.HasPrefix(path, prefix) {
			return true
		}
	}
	return false
}

func newFinanceProxy(rawTarget string) (http.Handler, error) {
	target, err := url.Parse(strings.TrimRight(strings.TrimSpace(rawTarget), "/"))
	if err != nil || target.Scheme == "" || target.Host == "" {
		return nil, fmt.Errorf("invalid FINANCE_API_BASE_URL %q", rawTarget)
	}

	transport := &http.Transport{
		Proxy: http.ProxyFromEnvironment,
		DialContext: (&net.Dialer{
			Timeout:   3 * time.Second,
			KeepAlive: 30 * time.Second,
		}).DialContext,
		ResponseHeaderTimeout: 20 * time.Second,
	}

	return &httputil.ReverseProxy{
		Transport: transport,
		Rewrite: func(pr *httputil.ProxyRequest) {
			pr.SetURL(target)
			pr.Out.Host = target.Host
			// The outer gzipHandler compresses the response once; a forwarded
			// Content-Encoding or Content-Length would corrupt the payload.
			pr.Out.Header.Del("Accept-Encoding")
			pr.Out.Header.Del("Connection")
		},
		ModifyResponse: func(resp *http.Response) error {
			resp.Header.Del("Content-Encoding")
			resp.Header.Del("Content-Length")
			resp.Header.Set("Cache-Control", "no-store")
			return nil
		},
		ErrorHandler: func(w http.ResponseWriter, r *http.Request, err error) {
			log.Printf("Finance backend proxy error (%s %s): %v", r.Method, r.URL.Path, err)
			sendJSON(w, http.StatusBadGateway, map[string]interface{}{
				"success": false,
				"message": "Finance backend unavailable",
			})
		},
	}, nil
}
