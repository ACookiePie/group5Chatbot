package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface HerbSearchMapper {

    @Select("SELECT id AS knowledgeId, name, alias, category, effects, notes, contraindication, source, "
            + "MATCH(name, alias, effects, notes, contraindication) AGAINST (#{query} IN NATURAL LANGUAGE MODE) AS score "
            + "FROM herb_knowledge WHERE deleted = 0 AND status = 1 "
            + "AND MATCH(name, alias, effects, notes, contraindication) AGAINST (#{query} IN NATURAL LANGUAGE MODE) "
            + "ORDER BY score DESC LIMIT #{topK}")
    List<KnowledgeHit> fullTextSearch(@Param("query") String query, @Param("topK") int topK);

    @Select("SELECT id AS knowledgeId, name, alias, category, effects, notes, contraindication, source, 1 AS score "
            + "FROM herb_knowledge WHERE deleted = 0 AND status = 1 AND ("
            + "name LIKE CONCAT('%', #{query}, '%') OR alias LIKE CONCAT('%', #{query}, '%') "
            + "OR effects LIKE CONCAT('%', #{query}, '%') OR notes LIKE CONCAT('%', #{query}, '%')) "
            + "ORDER BY id LIMIT #{topK}")
    List<KnowledgeHit> likeSearch(@Param("query") String query, @Param("topK") int topK);

    @Select("SELECT id AS knowledgeId, name, alias, category, effects, notes, contraindication, source, 1 AS score "
            + "FROM herb_knowledge WHERE id = #{id} AND deleted = 0 AND status = 1")
    KnowledgeHit findEnabledById(@Param("id") Long id);
}