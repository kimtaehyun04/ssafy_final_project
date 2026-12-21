package com.ssafy.bangboda.dao;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface VisitPhotoDao {
    int insert(Photo photo);
    List<Photo> findAll(@Param("visitId") Long visitId);
    int delete(@Param("visitId") Long visitId, @Param("photoId") Long photoId);

    @lombok.Getter
    @lombok.Setter
    class Photo {
        private Long id;
        private Long visitId;
        private String storageKey;
        private boolean aiConsent;
    }
}
