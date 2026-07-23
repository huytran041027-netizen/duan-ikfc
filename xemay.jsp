<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
  Created by IntelliJ IDEA.
  User: h2kma
  Date: 24/06/2026
  Time: 1:30 SA
  To change this template use File | Settings | File Templates.
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>Title</title>
</head>
<body>
<form action="/xemay/add" method="post">
    Ma: <input type="text" name="ma" value="${x1.ma}"> <br>
    Gia Nhap : <input type="text" name="gn" value="${x1.gn}"> <br>
    Trang Thai : <input type="text" name="tt" value="${x1.tt}"> <br>
    So Luong : <input type="text" name="sl" value="${x1.sl}"> <br>
    <button type="submit">Add</button>
</form>
<table border="1">
    <p style="color: red">${error}</p>
    <select name="" id="">
        <c:forEach items="${listL}" var="l">
            <option>${l.ten}</option>
        </c:forEach>
    </select>
    <tr>
        <th>id</th>
        <th>ma</th>
        <th>Gia nhap</th>
        <th>Trang Thai</th>
        <th>So luong</th>
        <th>Ma LXM</th>

    </tr>
    <c:forEach items="${listX}" var="x">
        <tr>
            <td>${x.id}</td>
            <td>${x.ma}</td>
            <td>${x.gn}</td>
            <td>${x.tt}</td>
            <td>${x.sl}</td>
            <td>${x.idlxm.ma}</td>
            <td><a href="/xemay/detail?id=${x.id}">Detail</a></td>
            <td><a href="/xemay/delete?id1=${x.id}">Delete</a></td>
            <td><a href="/xemay/view-update?id2=${x.id}">View Update</a></td>
        </tr>
    </c:forEach>
</table>

<c:forEach begin="1" end="${tst}" var="i">
    <a href="/xemay/hien-thi?trang=${i}">${i}</a>
</c:forEach>
</body>
</html>
