
package ir.iau.library.service;
import java.util.List;
import java.util.Map;
public interface SearchService {
    Map<String, Object> search(String q, int page, int size);
    List<String> suggest(String q, int limit);
}
