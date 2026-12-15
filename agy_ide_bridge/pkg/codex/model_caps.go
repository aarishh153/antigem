package codex

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

type endpointCaps struct {
	Images, Reasoning, Tools *bool
	Context, Output          int64
}

func (c *endpointCaps) fill(o endpointCaps) bool {
	added := false
	if c.Images == nil && o.Images != nil {
		c.Images, added = o.Images, true
	}
	if c.Reasoning == nil && o.Reasoning != nil {
		c.Reasoning, added = o.Reasoning, true
	}
	if c.Tools == nil && o.Tools != nil {
		c.Tools, added = o.Tools, true
	}
	if c.Context == 0 && o.Context > 0 {
		c.Context = o.Context
	}
	if c.Output == 0 && o.Output > 0 {
		c.Output = o.Output
	}
	return added
}

func boolPtr(b bool) *bool { return &b }

// describeModels fills in what each entry of a custom endpoint's /models response reports, falling back to models.dev.
func (m *Manager) describeModels(ctx context.Context, entries []map[string]interface{}) []ModelCaps {
	cat := m.loadCatalog(ctx)
	out := make([]ModelCaps, len(entries))
	for i, d := range entries {
		var c endpointCaps
		var from []string
		if c.fill(readEndpointCaps(d)) {
			from = append(from, "endpoint")
		}
		if cat != nil {
			if cc, ok := cat.lookup(strOf(d["id"])); ok && c.fill(cc) {
				from = append(from, "models.dev")
			}
		}
		out[i] = ModelCaps{Images: c.Images, Reasoning: c.Reasoning, Context: c.Context, Output: c.Output, Detected: strings.Join(from, " + ")}
	}
	return out
}

func jsonBool(v interface{}) *bool {
	if b, ok := v.(bool); ok {
		return &b
	}
	return nil
}

func jsonInt(v interface{}) int64 {
	switch n := v.(type) {
	case float64:
		if n > 0 {
			return int64(n)
		}
	case string:
		var i int64
		if err := json.Unmarshal([]byte(n), &i); err == nil && i > 0 {
			return i
		}
	}
	return 0
}

func jsonStrings(v interface{}) ([]string, bool) {
	list, ok := v.([]interface{})
	if !ok {
		return nil, false
	}
	out := make([]string, 0, len(list))
	for _, it := range list {
		if s, isStr := it.(string); isStr {
			out = append(out, strings.ToLower(strings.TrimSpace(s)))
		}
	}
	return out, true
}

func hasAnyWord(list []string, want ...string) bool {
	for _, s := range list {
		for _, w := range want {
			if s == w {
				return true
			}
		}
	}
	return false
}

func firstBool(o map[string]interface{}, keys ...string) *bool {
	for _, k := range keys {
		if b := jsonBool(o[k]); b != nil {
			return b
		}
	}
	return nil
}

func firstInt(o map[string]interface{}, keys ...string) int64 {
	for _, k := range keys {
		if n := jsonInt(o[k]); n > 0 {
			return n
		}
	}
	return 0
}

var (
	imageWords     = []string{"image", "images", "vision", "image_input"}
	reasoningWords = []string{"reasoning", "thinking", "include_reasoning", "reasoning_effort"}
	toolWords      = []string{"tools", "tool_use", "tool-use", "tool_calls", "tool_call", "tool-calling", "tool_calling", "function_calling", "function-calling"}
)

func modalitiesHaveImage(v interface{}) *bool {
	if list, ok := jsonStrings(v); ok && len(list) > 0 {
		return boolPtr(hasAnyWord(list, "image", "images", "vision"))
	}
	if s, ok := v.(string); ok && s != "" {
		in := strings.ToLower(strings.SplitN(s, "->", 2)[0])
		return boolPtr(strings.Contains(in, "image"))
	}
	return nil
}

func readEndpointCaps(d map[string]interface{}) endpointCaps {
	var c endpointCaps
	arch := objOf(d["architecture"])
	top := objOf(d["top_provider"])

	for _, v := range []interface{}{arch["input_modalities"], d["input_modalities"], d["supported_input_modalities"], objOf(d["modalities"])["input"], d["modalities"], arch["modality"]} {
		if c.Images = modalitiesHaveImage(v); c.Images != nil {
			break
		}
	}
	if c.Images == nil {
		c.Images = firstBool(d, "supports_vision", "supports_image_input", "supports_images", "vision")
	}
	if c.Images == nil {
		switch strings.ToLower(strOf(d["type"])) {
		case "vlm":
			c.Images = boolPtr(true)
		case "llm":
			c.Images = boolPtr(false)
		}
	}

	switch cv := d["capabilities"].(type) {
	case map[string]interface{}:
		if c.Images == nil {
			c.Images = firstBool(cv, "vision", "image_input", "images", "supports_vision")
		}
		c.Reasoning = firstBool(cv, "reasoning", "thinking")
		c.Tools = firstBool(cv, "function_calling", "tools", "tool_call", "tool_calling", "tool_use")
	case []interface{}:
		list, _ := jsonStrings(cv)
		if c.Images == nil && hasAnyWord(list, imageWords...) {
			c.Images = boolPtr(true)
		}
		if hasAnyWord(list, reasoningWords...) {
			c.Reasoning = boolPtr(true)
		}
		if hasAnyWord(list, toolWords...) {
			c.Tools = boolPtr(true)
		}
	}

	if params, ok := jsonStrings(d["supported_parameters"]); ok && len(params) > 0 {
		if c.Reasoning == nil {
			c.Reasoning = boolPtr(hasAnyWord(params, "reasoning", "include_reasoning"))
		}
		if c.Tools == nil {
			c.Tools = boolPtr(hasAnyWord(params, "tools", "tool_choice"))
		}
	}
	if c.Reasoning == nil {
		c.Reasoning = firstBool(d, "supports_reasoning", "reasoning")
	}
	if efforts, _ := effortsOf(d); len(efforts) > 0 {
		if c.Reasoning == nil {
			for _, e := range efforts {
				if e != "" && e != "none" {
					c.Reasoning = boolPtr(true)
					break
				}
			}
		}
	}
	if c.Tools == nil {
		c.Tools = firstBool(d, "supports_tools", "supports_function_calling", "function_calling", "tool_call")
	}

	c.Context = firstInt(d, "context_length", "max_context_length", "context_window", "max_model_len", "max_input_tokens", "input_token_limit", "inputTokenLimit")
	if c.Context == 0 {
		c.Context = firstInt(top, "context_length")
	}
	c.Output = firstInt(top, "max_completion_tokens")
	if c.Output == 0 {
		c.Output = firstInt(d, "max_output_tokens", "max_completion_tokens", "output_token_limit", "outputTokenLimit")
	}
	return c
}

var catalogURL = "https://models.dev/api.json"

const catalogMaxAge = 24 * time.Hour

type catalogModel struct {
	Attachment bool  `json:"attachment"`
	Reasoning  bool  `json:"reasoning"`
	ToolCall   *bool `json:"tool_call"`
	Modalities *struct {
		Input []string `json:"input"`
	} `json:"modalities"`
	Limit struct {
		Context int64 `json:"context"`
		Output  int64 `json:"output"`
	} `json:"limit"`
}

func (cm catalogModel) images() bool {
	if cm.Modalities != nil && len(cm.Modalities.Input) > 0 {
		for _, s := range cm.Modalities.Input {
			if strings.EqualFold(s, "image") {
				return true
			}
		}
		return false
	}
	return cm.Attachment
}

type modelCatalog struct {
	byID, byName map[string][]catalogModel
}

type catalogCache struct {
	mu     sync.Mutex
	cat    *modelCatalog
	loaded time.Time
}

func parseCatalog(data []byte) *modelCatalog {
	var raw map[string]struct {
		Models map[string]catalogModel `json:"models"`
	}
	if json.Unmarshal(data, &raw) != nil {
		return nil
	}
	cat := &modelCatalog{byID: map[string][]catalogModel{}, byName: map[string][]catalogModel{}}
	n := 0
	for _, p := range raw {
		for id, md := range p.Models {
			id = strings.ToLower(strings.TrimSpace(id))
			if id == "" {
				continue
			}
			cat.byID[id] = append(cat.byID[id], md)
			last := lastModelPart(id)
			cat.byName[last] = append(cat.byName[last], md)
			n++
		}
	}
	if n == 0 {
		return nil
	}
	return cat
}

func lastModelPart(id string) string {
	if i := strings.LastIndex(id, "/"); i >= 0 {
		return id[i+1:]
	}
	return id
}

func catalogKeys(id string) []string {
	id = strings.ToLower(strings.TrimSpace(id))
	keys := []string{id}
	for _, sep := range []string{":", "@"} {
		if i := strings.Index(id, sep); i > 0 {
			k := id[:i]
			if k != "" && k != id {
				keys = append(keys, k)
			}
		}
	}
	return keys
}

func (cat *modelCatalog) lookup(id string) (endpointCaps, bool) {
	if cat == nil {
		return endpointCaps{}, false
	}
	var found []catalogModel
	for _, k := range catalogKeys(id) {
		if found = cat.byID[k]; len(found) > 0 {
			break
		}
	}
	if len(found) == 0 {
		for _, k := range catalogKeys(id) {
			if found = cat.byName[lastModelPart(k)]; len(found) > 0 {
				break
			}
		}
	}
	if len(found) == 0 {
		return endpointCaps{}, false
	}
	var img, reason, tools, toolsKnown int
	var ctxs, outs []int64
	for _, md := range found {
		if md.images() {
			img++
		}
		if md.Reasoning {
			reason++
		}
		if md.ToolCall != nil {
			toolsKnown++
			if *md.ToolCall {
				tools++
			}
		}
		ctxs = append(ctxs, md.Limit.Context)
		outs = append(outs, md.Limit.Output)
	}
	half := func(n, of int) bool { return of > 0 && 2*n >= of }
	c := endpointCaps{
		Images:    boolPtr(half(img, len(found))),
		Reasoning: boolPtr(half(reason, len(found))),
		Context:   mostCommonInt(ctxs),
		Output:    mostCommonInt(outs),
	}
	if toolsKnown > 0 {
		c.Tools = boolPtr(half(tools, toolsKnown))
	}
	return c, true
}

func mostCommonInt(vals []int64) int64 {
	count := map[int64]int{}
	var best int64
	for _, v := range vals {
		if v <= 0 {
			continue
		}
		count[v]++
		if c, b := count[v], count[best]; best == 0 || c > b || c == b && v < best {
			best = v
		}
	}
	return best
}

func (m *Manager) catalogCachePath() string { return filepath.Join(m.codexHome(), "models_catalog.json") }

func (m *Manager) loadCatalog(ctx context.Context) *modelCatalog {
	m.catalog.mu.Lock()
	defer m.catalog.mu.Unlock()
	if m.catalog.cat != nil && time.Since(m.catalog.loaded) < catalogMaxAge {
		return m.catalog.cat
	}
	keep := func(cat *modelCatalog) *modelCatalog {
		m.catalog.cat, m.catalog.loaded = cat, time.Now()
		return cat
	}
	path := m.catalogCachePath()
	fromDisk := func(fresh bool) *modelCatalog {
		fi, err := os.Stat(path)
		if err != nil || fresh && time.Since(fi.ModTime()) > catalogMaxAge {
			return nil
		}
		if data, err := os.ReadFile(path); err == nil {
			return parseCatalog(data)
		}
		return nil
	}
	if cat := fromDisk(true); cat != nil {
		return keep(cat)
	}
	if data := downloadCatalog(ctx); data != nil {
		if cat := parseCatalog(data); cat != nil {
			_ = os.MkdirAll(filepath.Dir(path), 0700)
			_ = os.WriteFile(path, data, 0600)
			return keep(cat)
		}
	}
	if cat := fromDisk(false); cat != nil {
		m.catalog.cat, m.catalog.loaded = cat, time.Now().Add(-catalogMaxAge+10*time.Minute)
		return cat
	}
	return nil
}

func downloadCatalog(ctx context.Context) []byte {
	ctx, cancel := context.WithTimeout(ctx, 12*time.Second)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, catalogURL, nil)
	if err != nil {
		return nil
	}
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		return nil
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil
	}
	data, err := io.ReadAll(io.LimitReader(resp.Body, 64<<20))
	if err != nil {
		return nil
	}
	return data
}
