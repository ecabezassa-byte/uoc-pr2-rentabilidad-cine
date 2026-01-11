package uoc.edu.ecabezassa.pr2;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;

public class MovieResponse {

 private int page;
 private List<Movie> results;

 @JsonProperty("total_pages")
 private int totalPages;

 @JsonProperty("total_results")
 private int totalResults;

 public int getPage() { return page; }
 public void setPage(int page) { this.page = page; }

 public List<Movie> getResults() { return results; }
 public void setResults(List<Movie> results) { this.results = results; }

 public int getTotalPages() { return totalPages; }
 public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

 public int getTotalResults() { return totalResults; }
 public void setTotalResults(int totalResults) { this.totalResults = totalResults; }
}
