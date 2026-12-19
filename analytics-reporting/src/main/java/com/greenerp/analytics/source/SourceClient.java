package com.greenerp.analytics.source;

import java.util.List;
import java.util.Map;

public interface SourceClient {

    List<Map<String, Object>> list(String path);

    Map<String, Object> object(String path);
}
