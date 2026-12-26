package cn.algoflow.coach;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalid(MethodArgumentNotValidException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,e.getBindingResult().getFieldErrors().stream()
            .map(f->f.getField()+": "+f.getDefaultMessage()).sorted().reduce((a,b)->a+"; "+b).orElse("输入无效"));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalid(IllegalArgumentException e) { return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,e.getMessage()); }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail unreadable() { return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"JSON 格式或字段类型无效"); }
}
