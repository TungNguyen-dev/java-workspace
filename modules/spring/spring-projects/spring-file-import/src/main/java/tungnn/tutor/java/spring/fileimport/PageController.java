package tungnn.tutor.java.spring.fileimport;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class PageController {

    static final int RECENT_JOBS = 5;

    private static final int PAGE_SIZE = 20;

    private final ImportService imports;
    private final ProductRepository products;

    public PageController(ImportService imports, ProductRepository products) {
        this.imports = imports;
        this.products = products;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("jobs", imports.jobs(0, RECENT_JOBS).getContent());
        return "index";
    }

    @PostMapping("/imports")
    public String upload(@RequestPart("file") MultipartFile file) {
        return "redirect:/imports/" + imports.importFile(file).getId();
    }

    @GetMapping("/imports")
    public String history(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", imports.jobs(page, PAGE_SIZE));
        return "imports";
    }

    @GetMapping("/imports/{id}")
    public String detail(@PathVariable String id, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("job", imports.job(id));
        model.addAttribute("page", imports.errors(id, page, PAGE_SIZE));
        return "import";
    }

    @GetMapping("/products")
    public String products(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", products.findAll(PageUtils.of(page, PAGE_SIZE, Sort.by("sku"))));
        return "products";
    }

    // The failed job is already stored, so its page shows the reason
    @ExceptionHandler
    public String importFailed(ImportFileException e) {
        return "redirect:/imports/" + e.getJobId();
    }
}
