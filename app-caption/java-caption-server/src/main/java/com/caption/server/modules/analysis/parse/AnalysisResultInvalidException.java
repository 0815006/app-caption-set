package com.caption.server.modules.analysis.parse;
import java.util.List;
public class AnalysisResultInvalidException extends RuntimeException{
 private final List<String> errors;public AnalysisResultInvalidException(List<String> e){super(String.join("; ",e));errors=List.copyOf(e);}public List<String> getErrors(){return errors;}
}
