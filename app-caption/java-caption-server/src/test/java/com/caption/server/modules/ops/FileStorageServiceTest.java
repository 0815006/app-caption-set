package com.caption.server.modules.ops;

import static org.assertj.core.api.Assertions.*;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.ops.storage.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class FileStorageServiceTest {
 @TempDir Path root;
 FileStorageService storage;
 @BeforeEach void setup(){var p=new CaptionFileProperties();p.setRoot(root);storage=new FileStorageService(p);storage.initialize();}
 @Test void sanitizesTraversalAndKeepsFilesInsideRoot(){
  int i=0;
  for(String name:new String[]{"..\\evil.txt","../evil.txt","C:\\Windows\\x.txt","a/b.txt"}){
   var f=storage.store(1,"SYS",2,++i,1,name,"hello".getBytes(StandardCharsets.UTF_8),"UPLOAD");
   Path p=storage.resolveSafe(f.relativePath());assertThat(p).startsWith(root.toAbsolutePath().normalize());assertThat(p).exists();assertThat(f.safeName()).doesNotContain("..","/","\\");
  }
 }
 @Test void rejectsUnsafeResolveSizeExtensionAndArchives(){
  assertThatThrownBy(()->storage.resolveSafe("../x")).isInstanceOf(FileValidationException.class);
  assertThatThrownBy(()->storage.resolveSafe("C:/x")).isInstanceOf(FileValidationException.class);
  var props=new CaptionFileProperties();props.setRoot(root);props.setMaxSizeBytes(3);var tiny=new FileStorageService(props);tiny.initialize();
  assertThatThrownBy(()->tiny.store(1,"S",1,1,1,"a.txt","1234".getBytes(),"UPLOAD")).isInstanceOf(FileValidationException.class);
  assertThatThrownBy(()->storage.store(1,"S",1,1,1,"a.exe","x".getBytes(),"UPLOAD")).isInstanceOf(FileValidationException.class);
 }
 @Test void versionsAreIndependentAndArchiveRemovesOriginal(){
  var a=storage.store(1,"S",1,1,1,"a.txt","v1".getBytes(StandardCharsets.UTF_8),"UPLOAD");
  var b=storage.store(1,"S",1,1,2,"a.txt","v2".getBytes(StandardCharsets.UTF_8),"UPLOAD");
  assertThat(a.relativePath()).isNotEqualTo(b.relativePath());assertThat(storage.readText(a.relativePath(),100)).isEqualTo("v1");
  assertThat(a.checksumSha256()).hasSize(64);
  storage.archiveAndRemove(a.relativePath());
  assertThat(storage.resolveSafe(a.relativePath())).doesNotExist();
  assertThat(root.resolve("backups")).isDirectoryContaining(p->p.getFileName().toString().endsWith("a.txt"));
 }
}
