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
            + "name LIKE CONCAT('%', #{query}, '%') ESCAPE '!' "
            + "OR alias LIKE CONCAT('%', #{query}, '%') ESCAPE '!' "
            + "OR effects LIKE CONCAT('%', #{query}, '%') ESCAPE '!' "
            + "OR notes LIKE CONCAT('%', #{query}, '%') ESCAPE '!') "
            + "ORDER BY (name LIKE CONCAT('%', #{query}, '%') ESCAPE '!') DESC, "
            + "(alias LIKE CONCAT('%', #{query}, '%') ESCAPE '!') DESC, id LIMIT #{topK}")
    List<KnowledgeHit> likeSearch(@Param("query") String query, @Param("topK") int topK);

    @Select("SELECT id AS knowledgeId, name, alias, category, effects, notes, contraindication, source, 1 AS score "
            + "FROM herb_knowledge WHERE id = #{id} AND deleted = 0 AND status = 1")
    KnowledgeHit findEnabledById(@Param("id") Long id);
}